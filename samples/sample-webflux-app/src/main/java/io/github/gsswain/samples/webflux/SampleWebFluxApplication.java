package io.github.gsswain.samples.webflux;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Reactive Event Ledger sample application proving zero-version starter consumption. */
@SpringBootApplication
public class SampleWebFluxApplication {

  public static void main(String[] args) {
    SpringApplication.run(SampleWebFluxApplication.class, args);
  }
}
