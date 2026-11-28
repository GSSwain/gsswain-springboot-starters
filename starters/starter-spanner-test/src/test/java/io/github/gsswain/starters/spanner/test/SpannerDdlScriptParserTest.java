package io.github.gsswain.starters.spanner.test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourcePatternResolver;

class SpannerDdlScriptParserTest {

  @Test
  void parsesMultipleStatementsStrippingCommentsAndPreservingQuotedLiterals() {
    String script =
        """
        -- Leading line comment
        CREATE TABLE items (
          id STRING(36) NOT NULL,
          note STRING(100) DEFAULT ('keep; -- and ''quotes''')
        ) PRIMARY KEY (id);

        /* Multi-line
           block comment with ; inside */
        CREATE INDEX idx_items_note ON items(note);
        ;
        """;

    List<String> statements = SpannerDdlScriptParser.parse(script);
    assertThat(statements).hasSize(2);
    assertThat(statements.get(0))
        .startsWith("CREATE TABLE items")
        .contains("'keep; -- and ''quotes'''");
    assertThat(statements.get(1)).isEqualTo("CREATE INDEX idx_items_note ON items(note)");
  }

  @Test
  void handlesNullBlankAndTrailingStatementWithoutSemicolon() {
    assertThat(SpannerDdlScriptParser.parse(null)).isEmpty();
    assertThat(SpannerDdlScriptParser.parse("   -- only comment\n/* block */")).isEmpty();
    assertThat(SpannerDdlScriptParser.parse("CREATE TABLE t (id INT64) PRIMARY KEY (id)"))
        .containsExactly("CREATE TABLE t (id INT64) PRIMARY KEY (id)");
  }

  @Test
  void loadsAndSortsResourcesDeterministicallyAndWrapsIoErrors() throws Exception {
    ResourcePatternResolver resolver = mock(ResourcePatternResolver.class);

    Resource b =
        new ByteArrayResource("CREATE INDEX b ON a(id);".getBytes(StandardCharsets.UTF_8)) {
          @Override
          public String getFilename() {
            return "02-index.sql";
          }
        };
    Resource a =
        new ByteArrayResource(
            "CREATE TABLE a (id INT64) PRIMARY KEY (id);".getBytes(StandardCharsets.UTF_8)) {
          @Override
          public String getFilename() {
            return "01-table.sql";
          }
        };
    Resource missing = mock(Resource.class);
    when(missing.getFilename()).thenReturn("03-missing.sql");
    when(missing.exists()).thenReturn(false);

    when(resolver.getResources("classpath*:db/spanner/*.sql"))
        .thenReturn(new Resource[] {b, missing, a});

    assertThat(SpannerDdlScriptParser.loadStatements(resolver, List.of())).isEmpty();
    List<String> loaded =
        SpannerDdlScriptParser.loadStatements(
            resolver, List.of(" ", "classpath*:db/spanner/*.sql"));
    assertThat(loaded)
        .containsExactly("CREATE TABLE a (id INT64) PRIMARY KEY (id)", "CREATE INDEX b ON a(id)");

    when(resolver.getResources("bad-pattern")).thenThrow(new IOException("boom"));
    assertThatThrownBy(
            () -> SpannerDdlScriptParser.loadStatements(resolver, List.of("bad-pattern")))
        .isInstanceOf(UncheckedIOException.class);
  }
}
