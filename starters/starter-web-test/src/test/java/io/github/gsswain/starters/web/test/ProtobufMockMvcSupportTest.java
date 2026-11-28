package io.github.gsswain.starters.web.test;

import static io.github.gsswain.starters.web.test.ProtobufMockMvcSupport.acceptProtobuf;
import static io.github.gsswain.starters.web.test.ProtobufMockMvcSupport.protobufBody;
import static io.github.gsswain.starters.web.test.ProtobufMockMvcSupport.protobufContent;
import static io.github.gsswain.starters.web.test.ProtobufMockMvcSupport.protobufEquals;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.google.protobuf.Message;
import io.github.gsswain.starters.web.test.proto.WebTestFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.protobuf.ProtobufHttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

class ProtobufMockMvcSupportTest {

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    mockMvc =
        MockMvcBuilders.standaloneSetup(new FixtureController())
            .setMessageConverters(new ProtobufHttpMessageConverter())
            .build();
  }

  @Test
  void sendsAndAssertsProtobufPayloads() throws Exception {
    WebTestFixture request = WebTestFixture.newBuilder().setKey("k1").setValue("v1").build();
    WebTestFixture expected = WebTestFixture.newBuilder().setKey("k1").setValue("echo:v1").build();

    mockMvc
        .perform(post("/fixture").with(protobufBody(request)))
        .andExpect(status().isOk())
        .andExpect(protobufEquals(expected))
        .andExpect(
            protobufContent(
                WebTestFixture.class, actual -> assertThat(actual.getKey()).isEqualTo("k1")));

    mockMvc
        .perform(get("/fixture").with(acceptProtobuf()))
        .andExpect(status().isOk())
        .andExpect(
            protobufContent(
                WebTestFixture.class, actual -> assertThat(actual.getValue()).isEqualTo("static")));
  }

  @Test
  void failsWhenContentTypeIsNotProtobufOrParseFails() {
    assertThatThrownBy(() ->
            mockMvc
                .perform(get("/plain"))
                .andExpect(protobufContent(WebTestFixture.class, msg -> {})))
        .isInstanceOf(AssertionError.class);

    assertThatThrownBy(() -> ProtobufMockMvcSupport.parse(Message.class, new byte[0]))
        .isInstanceOf(IllegalStateException.class);
  }

  @RestController
  static class FixtureController {

    @PostMapping(
        value = "/fixture",
        consumes = "application/x-protobuf",
        produces = "application/x-protobuf")
    WebTestFixture echo(@RequestBody WebTestFixture fixture) {
      return WebTestFixture.newBuilder()
          .setKey(fixture.getKey())
          .setValue("echo:" + fixture.getValue())
          .build();
    }

    @GetMapping(value = "/fixture", produces = "application/x-protobuf")
    WebTestFixture read() {
      return WebTestFixture.newBuilder().setKey("id").setValue("static").build();
    }

    @GetMapping(value = "/plain", produces = "text/plain")
    String plain() {
      return "not-proto";
    }
  }
}
