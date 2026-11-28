package io.github.gsswain.starters.webclient;

import com.google.protobuf.Message;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.List;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpOutputMessage;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.http.converter.HttpMessageNotWritableException;
import org.springframework.http.converter.protobuf.ProtobufHttpMessageConverter;

/**
 * Binary Protocol Buffers {@link ProtobufHttpMessageConverter} for {@code RestClient} supporting
 * both {@code application/x-protobuf} and {@code application/protobuf} and advertising exact {@code
 * Content-Length} for clean HTTP/2 {@code h2c} POST interoperability.
 */
class ClientBinaryProtobufHttpMessageConverter extends ProtobufHttpMessageConverter {

  static final MediaType APPLICATION_X_PROTOBUF =
      MediaType.parseMediaType("application/x-protobuf");
  static final MediaType APPLICATION_PROTOBUF = MediaType.parseMediaType("application/protobuf");

  ClientBinaryProtobufHttpMessageConverter() {
    setSupportedMediaTypes(List.of(APPLICATION_X_PROTOBUF, APPLICATION_PROTOBUF));
  }

  @Override
  protected Long getContentLength(Message message, MediaType contentType) {
    if (isBinaryProtobuf(contentType)) {
      return (long) message.getSerializedSize();
    }
    return null;
  }

  @Override
  protected Message readInternal(Class<? extends Message> clazz, HttpInputMessage inputMessage)
      throws IOException, HttpMessageNotReadableException {
    MediaType contentType = inputMessage.getHeaders().getContentType();
    if (isBinaryProtobuf(contentType)) {
      Message.Builder builder = newMessageBuilder(clazz);
      builder.mergeFrom(inputMessage.getBody());
      return builder.build();
    }
    return super.readInternal(clazz, inputMessage);
  }

  @Override
  protected void writeInternal(Message message, HttpOutputMessage outputMessage)
      throws IOException, HttpMessageNotWritableException {
    MediaType contentType = outputMessage.getHeaders().getContentType();
    if (isBinaryProtobuf(contentType)) {
      message.writeTo(outputMessage.getBody());
      return;
    }
    super.writeInternal(message, outputMessage);
  }

  static boolean isBinaryProtobuf(MediaType mediaType) {
    return mediaType == null
        || APPLICATION_X_PROTOBUF.isCompatibleWith(mediaType)
        || APPLICATION_PROTOBUF.isCompatibleWith(mediaType);
  }

  private static Message.Builder newMessageBuilder(Class<? extends Message> clazz) {
    try {
      Method newBuilder = clazz.getMethod("newBuilder");
      return (Message.Builder) newBuilder.invoke(null);
    } catch (ReflectiveOperationException ex) {
      throw new IllegalStateException(
          "Could not instantiate Protobuf builder for " + clazz.getName(), ex);
    }
  }
}
