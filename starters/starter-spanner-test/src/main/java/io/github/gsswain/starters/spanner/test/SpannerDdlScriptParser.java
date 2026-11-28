package io.github.gsswain.starters.spanner.test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourcePatternResolver;

/**
 * Parses Google Cloud Spanner DDL scripts into individual DDL statements, stripping SQL comments
 * while preserving quoted string literals and deterministically ordering matched resources.
 */
public final class SpannerDdlScriptParser {

  private SpannerDdlScriptParser() {}

  /**
   * Resolves all resources matching {@code locations}, sorts them deterministically by filename and
   * description, and parses their DDL statements.
   *
   * @param resolver Spring resource pattern resolver
   * @param locations resource location patterns (e.g. {@code classpath*:db/spanner/*.sql})
   * @return ordered list of individual DDL statements
   */
  public static List<String> loadStatements(
      ResourcePatternResolver resolver, List<String> locations) {
    Objects.requireNonNull(resolver, "resolver must not be null");
    if (locations == null || locations.isEmpty()) {
      return List.of();
    }

    List<String> statements = new ArrayList<>();
    for (String location : locations) {
      if (location == null || location.isBlank()) {
        continue;
      }
      Resource[] resources;
      try {
        resources = resolver.getResources(location.trim());
      } catch (IOException ex) {
        throw new UncheckedIOException(
            "Failed to resolve Spanner DDL resources at location: " + location, ex);
      }
      Arrays.sort(
          resources,
          Comparator.comparing(
                  (Resource r) -> r.getFilename() != null ? r.getFilename() : "", String::compareTo)
              .thenComparing(Resource::getDescription));
      for (Resource resource : resources) {
        if (!resource.exists() || !resource.isReadable()) {
          continue;
        }
        try {
          String content = resource.getContentAsString(StandardCharsets.UTF_8);
          statements.addAll(parse(content));
        } catch (IOException ex) {
          throw new UncheckedIOException(
              "Failed to read Spanner DDL resource: " + resource.getDescription(), ex);
        }
      }
    }
    return List.copyOf(statements);
  }

  /**
   * Parses a raw SQL/DDL script into trimmed, non-empty DDL statements separated by {@code ;}.
   * Supports {@code --} single-line comments, {@code /* ... * /} block comments, and single-quoted
   * string literals.
   *
   * @param script raw SQL script text
   * @return list of individual statements without trailing semicolons
   */
  public static List<String> parse(String script) {
    if (script == null || script.isBlank()) {
      return List.of();
    }

    List<String> statements = new ArrayList<>();
    StringBuilder current = new StringBuilder();
    boolean inSingleQuote = false;
    boolean inLineComment = false;
    boolean inBlockComment = false;

    int length = script.length();
    for (int i = 0; i < length; i++) {
      char c = script.charAt(i);
      char next = (i + 1 < length) ? script.charAt(i + 1) : '\0';

      if (inLineComment) {
        if (c == '\n') {
          inLineComment = false;
          current.append('\n');
        }
        continue;
      }

      if (inBlockComment) {
        if (c == '*' && next == '/') {
          inBlockComment = false;
          i++;
        }
        continue;
      }

      if (inSingleQuote) {
        current.append(c);
        if (c == '\'' && next == '\'') {
          current.append(next);
          i++;
        } else if (c == '\'') {
          inSingleQuote = false;
        }
        continue;
      }

      if (c == '-' && next == '-') {
        inLineComment = true;
        i++;
        continue;
      }
      if (c == '/' && next == '*') {
        inBlockComment = true;
        i++;
        continue;
      }
      if (c == '\'') {
        inSingleQuote = true;
        current.append(c);
        continue;
      }
      if (c == ';') {
        addIfNonBlank(statements, current);
        current.setLength(0);
        continue;
      }
      current.append(c);
    }

    addIfNonBlank(statements, current);
    return List.copyOf(statements);
  }

  private static void addIfNonBlank(List<String> statements, StringBuilder buffer) {
    String trimmed = buffer.toString().trim();
    if (!trimmed.isEmpty()) {
      statements.add(trimmed);
    }
  }
}
