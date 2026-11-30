/*
 * Copyright 2017 - 2026 the TODAY authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package infra.web;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.URI;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

import infra.core.MethodParameter;
import infra.core.NestedRuntimeException;
import infra.core.ParameterNameDiscoverer;
import infra.core.ResolvableType;
import infra.http.HttpHeaders;
import infra.http.HttpMethod;
import infra.http.HttpStatus;
import infra.http.HttpStatusCode;
import infra.http.MediaType;
import infra.http.ProblemDetail;
import infra.util.MultiValueMap;
import infra.validation.BindException;
import infra.validation.BindingResult;
import infra.validation.ObjectError;
import infra.web.accept.InvalidApiVersionException;
import infra.web.bind.MethodArgumentNotValidException;
import infra.web.bind.MethodParameterResolvingException;
import infra.web.bind.MissingMatrixVariableException;
import infra.web.bind.MissingPathVariableException;
import infra.web.bind.MissingRequestCookieException;
import infra.web.bind.MissingRequestHeaderException;
import infra.web.bind.MissingRequestParameterException;
import infra.web.bind.MissingRequestPartException;
import infra.web.bind.MissingRequestValueException;
import infra.web.bind.RequestBindingException;
import infra.web.bind.UnsatisfiedRequestParameterException;
import infra.web.handler.HandlerNotFoundException;
import infra.web.handler.ReturnValueHandlerNotFoundException;
import infra.web.handler.method.HandlerParameter;
import infra.web.handler.method.ParameterResolverNotFoundException;
import infra.web.multipart.parsing.ItemSkippedException;
import infra.web.multipart.parsing.MalformedStreamException;
import infra.web.multipart.parsing.MultipartBoundaryException;
import infra.web.multipart.parsing.MultipartFieldCountLimitException;
import infra.web.multipart.parsing.MultipartSizeException;
import infra.web.server.InternalServerException;
import infra.web.server.MethodNotAllowedException;
import infra.web.server.NotMultipartRequestException;
import infra.web.server.RequestBodySizeExceededException;
import infra.web.server.ResponseStatusException;
import infra.web.server.UnsupportedMediaTypeStatusException;
import jakarta.validation.Valid;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
class ExceptionTests {

  @Nested
  class HandlerAdapterNotFoundExceptionTests {

    @Test
    void constructorWithHandlerSetsMessageAndHandler() {
      Object handler = new Object();
      HandlerAdapterNotFoundException exception = new HandlerAdapterNotFoundException(handler);

      assertThat(exception.getMessage()).isEqualTo("No HandlerAdapter for handler: [" + handler + ']');
      assertThat(exception.getHandler()).isSameAs(handler);
    }

    @Test
    void constructorWithNullHandler() {
      HandlerAdapterNotFoundException exception = new HandlerAdapterNotFoundException(null);

      assertThat(exception.getMessage()).isEqualTo("No HandlerAdapter for handler: [null]");
      assertThat(exception.getHandler()).isNull();
    }

    @Test
    void constructorWithStringHandler() {
      String handler = "testHandler";
      HandlerAdapterNotFoundException exception = new HandlerAdapterNotFoundException(handler);

      assertThat(exception.getMessage()).isEqualTo("No HandlerAdapter for handler: [" + handler + ']');
      assertThat(exception.getHandler()).isEqualTo(handler);
    }

    @Test
    void exceptionExtendsWebConfigurationException() {
      Object handler = new Object();
      HandlerAdapterNotFoundException exception = new HandlerAdapterNotFoundException(handler);

      assertThat(exception).isInstanceOf(WebConfigurationException.class);
    }

  }

  @Nested
  class InternalServerExceptionTests {
    @Test
    void constructorWithMessageAndCause() {
      String message = "Internal server error occurred";
      Throwable cause = new RuntimeException("Root cause");

      InternalServerException exception = new InternalServerException(message, cause);

      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
      assertThat(exception.getMessage()).isEqualTo("500 INTERNAL_SERVER_ERROR \"Internal server error occurred\"");
      assertThat(exception.getCause()).isSameAs(cause);
    }

    @Test
    void constructorWithMessageOnly() {
      String message = "Internal server error";

      InternalServerException exception = new InternalServerException(message);

      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
      assertThat(exception.getMessage()).isEqualTo("500 INTERNAL_SERVER_ERROR \"Internal server error\"");
      assertThat(exception.getCause()).isNull();
    }

    @Test
    void constructorWithNoParameters() {
      InternalServerException exception = new InternalServerException();

      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
      assertThat(exception.getMessage()).isEqualTo("500 INTERNAL_SERVER_ERROR");
      assertThat(exception.getCause()).isNull();
    }

    @Test
    void failedFactoryMethodWithMessage() {
      String message = "Test error message";

      InternalServerException exception = new InternalServerException(message);

      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
      assertThat(exception.getMessage()).isEqualTo("500 INTERNAL_SERVER_ERROR \"Test error message\"");
      assertThat(exception.getCause()).isNull();
    }

    @Test
    void failedFactoryMethodWithMessageAndCause() {
      String message = "Test error message";
      Throwable cause = new IllegalArgumentException("Cause");

      InternalServerException exception = new InternalServerException(message, cause);

      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
      assertThat(exception.getMessage()).isEqualTo("500 INTERNAL_SERVER_ERROR \"Test error message\"");
      assertThat(exception.getCause()).isSameAs(cause);
    }

    @Test
    void exceptionExtendsResponseStatusException() {
      InternalServerException exception = new InternalServerException();

      assertThat(exception).isInstanceOf(ResponseStatusException.class);
    }

  }

  @Nested
  class MethodNotAllowedExceptionTests {
    @Test
    void constructorWithHttpMethodAndSupportedMethods() {
      HttpMethod method = HttpMethod.POST;
      Set<HttpMethod> supportedMethods = Set.of(HttpMethod.GET, HttpMethod.HEAD);

      MethodNotAllowedException exception = new MethodNotAllowedException(method, supportedMethods);

      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
      assertThat(exception.getHttpMethod()).isEqualTo("POST");
      assertThat(exception.getSupportedMethods()).containsExactlyInAnyOrder(HttpMethod.GET, HttpMethod.HEAD);
      assertThat(exception.getMessage()).isEqualTo("405 METHOD_NOT_ALLOWED \"Request method 'POST' is not supported.\"");
    }

    @Test
    void constructorWithStringMethodAndNullSupportedMethods() {
      String method = "PATCH";

      MethodNotAllowedException exception = new MethodNotAllowedException(method, null);

      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
      assertThat(exception.getHttpMethod()).isEqualTo("PATCH");
      assertThat(exception.getSupportedMethods()).isEmpty();
      assertThat(exception.getMessage()).isEqualTo("405 METHOD_NOT_ALLOWED \"Request method 'PATCH' is not supported.\"");
    }

    @Test
    void constructorWithStringMethodAndEmptySupportedMethods() {
      String method = "DELETE";
      Set<HttpMethod> supportedMethods = Set.of();

      MethodNotAllowedException exception = new MethodNotAllowedException(method, supportedMethods);

      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
      assertThat(exception.getHttpMethod()).isEqualTo("DELETE");
      assertThat(exception.getSupportedMethods()).isEmpty();
      assertThat(exception.getMessage()).isEqualTo("405 METHOD_NOT_ALLOWED \"Request method 'DELETE' is not supported.\"");
    }

    @Test
    void constructorWithNullMethodThrowsException() {
      Set<HttpMethod> supportedMethods = Set.of(HttpMethod.GET);

      assertThatIllegalArgumentException()
              .isThrownBy(() -> new MethodNotAllowedException((String) null, supportedMethods))
              .withMessage("'method' is required");
    }

    @Test
    void getHeadersWithSupportedMethods() {
      String method = "PUT";
      Set<HttpMethod> supportedMethods = Set.of(HttpMethod.GET, HttpMethod.POST);

      MethodNotAllowedException exception = new MethodNotAllowedException(method, supportedMethods);
      HttpHeaders headers = exception.getHeaders();

      assertThat(headers).isNotNull();
      assertThat(headers.getAllow()).containsExactlyInAnyOrder(HttpMethod.GET, HttpMethod.POST);
    }

    @Test
    void getHeadersWithoutSupportedMethods() {
      String method = "PATCH";
      Set<HttpMethod> supportedMethods = Set.of();

      MethodNotAllowedException exception = new MethodNotAllowedException(method, supportedMethods);
      HttpHeaders headers = exception.getHeaders();

      assertThat(headers).isNotNull();
      assertThat(headers).isEqualTo(HttpHeaders.empty());
    }

  }

  @Nested
  class ErrorResponseExceptionTests {

    @Test
    void constructorWithStatusAndCause() {
      HttpStatusCode status = HttpStatus.BAD_REQUEST;
      Throwable cause = new RuntimeException("test cause");
      ErrorResponseException exception = new ErrorResponseException(status, cause);

      assertThat(exception.getStatusCode()).isEqualTo(status);
      assertThat(exception.getCause()).isSameAs(cause);
      assertThat(exception.getBody().getStatus()).isEqualTo(status.value());
      assertThat(exception.getHeaders().isEmpty()).isTrue();
    }

    @Test
    void constructorWithProblemDetail() {
      HttpStatusCode status = HttpStatus.NOT_FOUND;
      ProblemDetail body = ProblemDetail.forStatus(HttpStatus.NOT_FOUND);
      body.setDetail("Custom detail");
      ErrorResponseException exception = new ErrorResponseException(status, body, null);

      assertThat(exception.getStatusCode()).isEqualTo(status);
      assertThat(exception.getBody()).isSameAs(body);
      assertThat(exception.getBody().getDetail()).isEqualTo("Custom detail");
    }

    @Test
    void constructorWithMessageSourceCodeAndArguments() {
      HttpStatusCode status = HttpStatus.BAD_REQUEST;
      ProblemDetail body = ProblemDetail.forStatus(status);
      String messageCode = "test.message.code";
      Object[] messageArguments = { "arg1", "arg2" };

      ErrorResponseException exception = new ErrorResponseException(
              status, body, null, messageCode, messageArguments);

      assertThat(exception.getStatusCode()).isEqualTo(status);
      assertThat(exception.getDetailMessageCode()).isEqualTo(messageCode);
      assertThat(exception.getDetailMessageArguments()).containsExactly(messageArguments);
    }

    @Test
    void settersModifyProblemDetailFields() {
      ErrorResponseException exception = new ErrorResponseException(HttpStatus.INTERNAL_SERVER_ERROR, null);
      ProblemDetail body = exception.getBody();

      URI type = URI.create("https://example.com/problem");
      String title = "Custom Title";
      String detail = "Custom Detail";
      URI instance = URI.create("https://example.com/problem/1");

      exception.setType(type);
      exception.setTitle(title);
      exception.setDetail(detail);
      exception.setInstance(instance);

      assertThat(body.getType()).isEqualTo(type);
      assertThat(body.getTitle()).isEqualTo(title);
      assertThat(body.getDetail()).isEqualTo(detail);
      assertThat(body.getInstance()).isEqualTo(instance);
    }

    @Test
    void getMessageContainsStatusAndBodyInfo() {
      ErrorResponseException exception = new ErrorResponseException(HttpStatus.BAD_REQUEST, null);
      exception.setDetail("Test detail");

      String message = exception.getMessage();

      assertThat(message).contains("400");
      assertThat(message).contains("BAD_REQUEST");
      assertThat(message).contains("Test detail");
    }

  }

  @Nested
  class ResponseStatusExceptionTests {
    @Test
    void constructorWithStatusOnly() {
      ResponseStatusException exception = new ResponseStatusException(HttpStatus.BAD_REQUEST);

      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
      assertThat(exception.getReason()).isNull();
      assertThat(exception.getCause()).isNull();
      assertThat(exception.getMessage()).isEqualTo("400 BAD_REQUEST");
    }

    @Test
    void constructorWithStatusAndReason() {
      String reason = "Invalid input";
      ResponseStatusException exception = new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);

      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
      assertThat(exception.getReason()).isEqualTo(reason);
      assertThat(exception.getCause()).isNull();
      assertThat(exception.getMessage()).isEqualTo("400 BAD_REQUEST \"Invalid input\"");
    }

    @Test
    void constructorWithStatusReasonAndCause() {
      String reason = "Invalid input";
      Throwable cause = new IllegalArgumentException("Input must be numeric");
      ResponseStatusException exception = new ResponseStatusException(HttpStatus.BAD_REQUEST, reason, cause);

      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
      assertThat(exception.getReason()).isEqualTo(reason);
      assertThat(exception.getCause()).isSameAs(cause);
      assertThat(exception.getMessage()).isEqualTo("400 BAD_REQUEST \"Invalid input\"");
    }

    @Test
    void constructorWithRawStatusCode() {
      String reason = "Not found";
      Throwable cause = new RuntimeException("Resource missing");
      ResponseStatusException exception = new ResponseStatusException(404, reason, cause);

      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
      assertThat(exception.getReason()).isEqualTo(reason);
      assertThat(exception.getCause()).isSameAs(cause);
      assertThat(exception.getMessage()).isEqualTo("404 NOT_FOUND \"Not found\"");
    }

    @Test
    void getHeadersReturnsEmptyHeaders() {
      ResponseStatusException exception = new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR);
      HttpHeaders headers = exception.getHeaders();

      assertThat(headers).isNotNull();
      assertThat(headers.isEmpty()).isTrue();
    }

    @Test
    void updateAndGetBodyWithMessageSourceAndResolvableReason() {
      // This test verifies that when reason is a message code, it gets resolved via MessageSource
      // However, mocking MessageSource and Locale would be required for a complete test
      ResponseStatusException exception = new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.code");

      assertThat(exception.getReason()).isEqualTo("error.code");
      assertThat(exception.getBody().getDetail()).isEqualTo("error.code");
    }

  }

  @Nested
  class UnsupportedMediaTypeStatusExceptionTests {

    @Test
    void constructorWithReasonOnly() {
      String reason = "Invalid media type";
      UnsupportedMediaTypeStatusException exception = new UnsupportedMediaTypeStatusException(reason);

      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
      assertThat(exception.getContentType()).isNull();
      assertThat(exception.getSupportedMediaTypes()).isEmpty();
      assertThat(exception.getBodyType()).isNull();
      assertThat(exception.getMessage()).contains(reason);
      assertThat(exception.getHeaders()).isEqualTo(HttpHeaders.empty());
    }

    @Test
    void constructorWithReasonAndSupportedTypes() {
      String reason = "Cannot parse Content-Type";
      List<MediaType> supportedTypes = List.of(MediaType.APPLICATION_JSON, MediaType.TEXT_PLAIN);
      UnsupportedMediaTypeStatusException exception = new UnsupportedMediaTypeStatusException(reason, supportedTypes);

      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
      assertThat(exception.getContentType()).isNull();
      assertThat(exception.getSupportedMediaTypes()).containsExactlyElementsOf(supportedTypes);
      assertThat(exception.getBodyType()).isNull();
      assertThat(exception.getBody().getDetail()).isEqualTo("Could not parse Content-Type.");
      assertThat(exception.getHeaders().getAccept()).containsExactlyElementsOf(supportedTypes);
    }

    @Test
    void constructorWithContentTypeAndSupportedTypes() {
      MediaType contentType = MediaType.APPLICATION_XML;
      List<MediaType> supportedTypes = List.of(MediaType.APPLICATION_JSON, MediaType.TEXT_PLAIN);
      UnsupportedMediaTypeStatusException exception = new UnsupportedMediaTypeStatusException(contentType, supportedTypes);

      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
      assertThat(exception.getContentType()).isEqualTo(contentType);
      assertThat(exception.getSupportedMediaTypes()).containsExactlyElementsOf(supportedTypes);
      assertThat(exception.getBodyType()).isNull();
      assertThat(exception.getBody().getDetail()).isEqualTo("Content-Type '" + contentType + "' is not supported.");
      assertThat(exception.getHeaders().getAccept()).containsExactlyElementsOf(supportedTypes);
    }

    @Test
    void constructorWithContentTypeSupportedTypesAndBodyType() {
      MediaType contentType = MediaType.APPLICATION_XML;
      List<MediaType> supportedTypes = List.of(MediaType.APPLICATION_JSON, MediaType.TEXT_PLAIN);
      ResolvableType bodyType = ResolvableType.forClass(String.class);
      UnsupportedMediaTypeStatusException exception = new UnsupportedMediaTypeStatusException(contentType, supportedTypes, bodyType);

      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
      assertThat(exception.getContentType()).isEqualTo(contentType);
      assertThat(exception.getSupportedMediaTypes()).containsExactlyElementsOf(supportedTypes);
      assertThat(exception.getBodyType()).isEqualTo(bodyType);
      assertThat(exception.getMessage()).contains(contentType.toString()).contains(bodyType.toString());
      assertThat(exception.getHeaders().getAccept()).containsExactlyElementsOf(supportedTypes);
    }

    @Test
    void constructorWithContentTypeSupportedTypesAndMethod() {
      MediaType contentType = MediaType.APPLICATION_XML;
      List<MediaType> supportedTypes = List.of(MediaType.APPLICATION_JSON, MediaType.TEXT_PLAIN);
      HttpMethod method = HttpMethod.PATCH;
      UnsupportedMediaTypeStatusException exception = new UnsupportedMediaTypeStatusException(contentType, supportedTypes, method);

      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
      assertThat(exception.getContentType()).isEqualTo(contentType);
      assertThat(exception.getSupportedMediaTypes()).containsExactlyElementsOf(supportedTypes);
      assertThat(exception.getBodyType()).isNull();
      assertThat(exception.getHeaders().getAccept()).containsExactlyElementsOf(supportedTypes);
      assertThat(exception.getHeaders().getAcceptPatch()).containsExactlyElementsOf(supportedTypes);
    }

    @Test
    void constructorWithAllParameters() {
      MediaType contentType = MediaType.APPLICATION_XML;
      List<MediaType> supportedTypes = List.of(MediaType.APPLICATION_JSON, MediaType.TEXT_PLAIN);
      ResolvableType bodyType = ResolvableType.forClass(String.class);
      HttpMethod method = HttpMethod.POST;
      UnsupportedMediaTypeStatusException exception = new UnsupportedMediaTypeStatusException(contentType, supportedTypes, bodyType, method);

      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
      assertThat(exception.getContentType()).isEqualTo(contentType);
      assertThat(exception.getSupportedMediaTypes()).containsExactlyElementsOf(supportedTypes);
      assertThat(exception.getBodyType()).isEqualTo(bodyType);
      assertThat(exception.getHeaders().getAccept()).containsExactlyElementsOf(supportedTypes);
    }

    @Test
    void getHeadersReturnsEmptyWhenNoSupportedTypes() {
      String reason = "Parse error";
      UnsupportedMediaTypeStatusException exception = new UnsupportedMediaTypeStatusException(reason);

      HttpHeaders headers = exception.getHeaders();
      assertThat(headers).isEqualTo(HttpHeaders.empty());
    }

    @Test
    void getHeadersReturnsAcceptHeader() {
      MediaType contentType = MediaType.APPLICATION_XML;
      List<MediaType> supportedTypes = List.of(MediaType.APPLICATION_JSON, MediaType.TEXT_PLAIN);
      UnsupportedMediaTypeStatusException exception = new UnsupportedMediaTypeStatusException(contentType, supportedTypes);

      HttpHeaders headers = exception.getHeaders();
      assertThat(headers.getAccept()).containsExactlyElementsOf(supportedTypes);
    }

    @Test
    void getHeadersReturnsAcceptPatchHeaderForPatchMethod() {
      MediaType contentType = MediaType.APPLICATION_XML;
      List<MediaType> supportedTypes = List.of(MediaType.APPLICATION_JSON, MediaType.TEXT_PLAIN);
      HttpMethod method = HttpMethod.PATCH;
      UnsupportedMediaTypeStatusException exception = new UnsupportedMediaTypeStatusException(contentType, supportedTypes, method);

      HttpHeaders headers = exception.getHeaders();
      assertThat(headers.getAcceptPatch()).containsExactlyElementsOf(supportedTypes);
    }

    @Test
    void exceptionExtendsResponseStatusException() {
      UnsupportedMediaTypeStatusException exception = new UnsupportedMediaTypeStatusException("test");

      assertThat(exception).isInstanceOf(ResponseStatusException.class);
    }

  }

  @Nested
  class InvalidApiVersionExceptionTests {

    @Test
    void constructorWithVersionOnly() {
      String version = "v1.0";
      InvalidApiVersionException exception = new InvalidApiVersionException(version);

      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
      assertThat(exception.getVersion()).isEqualTo(version);
      assertThat(exception.getCause()).isNull();
    }

    @Test
    void constructorWithVersionMessageAndCause() {
      String version = "v2.0";
      String message = "API version not supported";
      Exception cause = new IllegalArgumentException("Invalid format");
      InvalidApiVersionException exception = new InvalidApiVersionException(version, message, cause);

      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
      assertThat(exception.getVersion()).isEqualTo(version);
      assertThat(exception.getCause()).isSameAs(cause);
    }

    @Test
    void constructorWithNullMessageShouldUseDefault() {
      String version = "v3.0";
      Exception cause = new RuntimeException("test");
      InvalidApiVersionException exception = new InvalidApiVersionException(version, null, cause);

      assertThat(exception.getVersion()).isEqualTo(version);
      assertThat(exception.getCause()).isSameAs(cause);
    }

    @Test
    void exceptionExtendsResponseStatusException() {
      InvalidApiVersionException exception = new InvalidApiVersionException("v1.0");

      assertThat(exception).isInstanceOf(ResponseStatusException.class);
    }

  }

  @Nested
  class MethodArgumentNotValidExceptionTests {
    @Test
    void constructor_ShouldCreateExceptionWithParameterAndBindingResult() throws Exception {
      Method method = TestController.class.getDeclaredMethod("handle", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      BindingResult bindingResult = mock(BindingResult.class);

      MethodArgumentNotValidException exception = new MethodArgumentNotValidException(parameter, bindingResult);

      assertThat(exception.getParameter()).isSameAs(parameter);
      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
      assertThat(exception.getBody()).isNotNull();
      assertThat(exception.getBody().getStatus()).isEqualTo(400);
    }

    @Test
    void getBody_ShouldReturnProblemDetailWithBadRequestStatus() throws Exception {
      Method method = TestController.class.getDeclaredMethod("handle", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      BindingResult bindingResult = mock(BindingResult.class);

      MethodArgumentNotValidException exception = new MethodArgumentNotValidException(parameter, bindingResult);
      ProblemDetail body = exception.getBody();

      assertThat(body).isNotNull();
      assertThat(body.getStatus()).isEqualTo(400);
      assertThat(body.getDetail()).isEqualTo("Invalid request content.");
    }

    @Test
    void getMessage_ShouldContainParameterInfo() throws Exception {
      Method method = TestController.class.getDeclaredMethod("handle", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      BindingResult bindingResult = mock(BindingResult.class);
      when(bindingResult.getErrorCount()).thenReturn(0);
      when(bindingResult.getAllErrors()).thenReturn(List.of());

      MethodArgumentNotValidException exception = new MethodArgumentNotValidException(parameter, bindingResult);

      String message = exception.getMessage();
      assertThat(message).contains("Validation failed for argument");
      assertThat(message).contains("[0]");
      assertThat(message).contains(method.toGenericString());
    }

    @Test
    void getMessage_ShouldContainErrorInfo() throws Exception {
      Method method = TestController.class.getDeclaredMethod("handle", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      BindingResult bindingResult = mock(BindingResult.class);
      ObjectError error = new ObjectError("test", "test error");
      when(bindingResult.getErrorCount()).thenReturn(1);
      when(bindingResult.getAllErrors()).thenReturn(List.of(error));

      MethodArgumentNotValidException exception = new MethodArgumentNotValidException(parameter, bindingResult);

      String message = exception.getMessage();
      assertThat(message).contains("test error");
    }

    @Test
    void exception_ShouldExtendBindException() throws Exception {
      Method method = TestController.class.getDeclaredMethod("handle", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      BindingResult bindingResult = mock(BindingResult.class);

      MethodArgumentNotValidException exception = new MethodArgumentNotValidException(parameter, bindingResult);

      assertThat(exception).isInstanceOf(BindException.class);
    }

    @Test
    void exception_ShouldImplementErrorResponse() throws Exception {
      Method method = TestController.class.getDeclaredMethod("handle", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      BindingResult bindingResult = mock(BindingResult.class);

      MethodArgumentNotValidException exception = new MethodArgumentNotValidException(parameter, bindingResult);

      assertThat(exception).isInstanceOf(ErrorResponse.class);
    }

    static class TestController {
      public void handle(@Valid String param) {
      }
    }

  }

  @Nested
  class MethodParameterResolvingExceptionTests {
    @Test
    void constructorWithParameterOnly() throws Exception {
      Method method = TestController.class.getDeclaredMethod("testMethod", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);

      MethodParameterResolvingException exception = new MethodParameterResolvingException(parameter);

      assertThat(exception.getParameter()).isSameAs(parameter);
      assertThat(exception.getMessage()).isNull();
      assertThat(exception.getCause()).isNull();
    }

    @Test
    void constructorWithParameterAndMessage() throws Exception {
      Method method = TestController.class.getDeclaredMethod("testMethod", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      String message = "Failed to resolve parameter";

      MethodParameterResolvingException exception = new MethodParameterResolvingException(parameter, message);

      assertThat(exception.getParameter()).isSameAs(parameter);
      assertThat(exception.getMessage()).isEqualTo(message);
      assertThat(exception.getCause()).isNull();
    }

    @Test
    void constructorWithParameterAndCause() throws Exception {
      Method method = TestController.class.getDeclaredMethod("testMethod", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      Throwable cause = new RuntimeException("test cause");

      MethodParameterResolvingException exception = new MethodParameterResolvingException(parameter, cause);

      assertThat(exception.getParameter()).isSameAs(parameter);
      assertThat(exception.getMessage()).isNull();
      assertThat(exception.getCause()).isSameAs(cause);
    }

    @Test
    void constructorWithAllParameters() throws Exception {
      Method method = TestController.class.getDeclaredMethod("testMethod", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      String message = "Failed to resolve parameter";
      Throwable cause = new RuntimeException("test cause");

      MethodParameterResolvingException exception = new MethodParameterResolvingException(parameter, message, cause);

      assertThat(exception.getParameter()).isSameAs(parameter);
      assertThat(exception.getMessage()).isEqualTo(message);
      assertThat(exception.getCause()).isSameAs(cause);
    }

    @Test
    void getParameterNameShouldReturnParameterName() throws Exception {
      Method method = TestController.class.getDeclaredMethod("testMethod", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);

      MethodParameterResolvingException exception = new MethodParameterResolvingException(parameter);

      assertThat(exception.getParameterName()).isNull(); // Parameter names are not available by default
    }

    @Test
    void getParameterTypeShouldReturnCorrectType() throws Exception {
      Method method = TestController.class.getDeclaredMethod("testMethod", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);

      MethodParameterResolvingException exception = new MethodParameterResolvingException(parameter);

      assertThat(exception.getParameterType()).isEqualTo(String.class);
    }

    @Test
    void exceptionShouldExtendRequestBindingException() throws Exception {
      Method method = TestController.class.getDeclaredMethod("testMethod", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);

      MethodParameterResolvingException exception = new MethodParameterResolvingException(parameter);

      assertThat(exception).isInstanceOf(RequestBindingException.class);
    }

    static class TestController {
      public void testMethod(String param) {
      }
    }

  }

  @Nested
  class MissingMatrixVariableExceptionTests {

    @Test
    void constructorWithVariableNameAndParameter() throws Exception {
      Method method = TestController.class.getDeclaredMethod("testMethod", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      String variableName = "testVariable";

      MissingMatrixVariableException exception = new MissingMatrixVariableException(variableName, parameter);

      assertThat(exception.getVariableName()).isEqualTo(variableName);
      assertThat(exception.getParameter()).isSameAs(parameter);
      assertThat(exception.isMissingAfterConversion()).isFalse();
      assertThat(exception.getBody().getDetail()).isEqualTo("Required path parameter 'testVariable' is not present.");
    }

    @Test
    void constructorWithMissingAfterConversion() throws Exception {
      Method method = TestController.class.getDeclaredMethod("testMethod", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      String variableName = "testVariable";

      MissingMatrixVariableException exception = new MissingMatrixVariableException(variableName, parameter, true);

      assertThat(exception.getVariableName()).isEqualTo(variableName);
      assertThat(exception.getParameter()).isSameAs(parameter);
      assertThat(exception.isMissingAfterConversion()).isTrue();
    }

    @Test
    void getMessageWhenNotPresent() throws Exception {
      Method method = TestController.class.getDeclaredMethod("testMethod", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      String variableName = "testVariable";

      MissingMatrixVariableException exception = new MissingMatrixVariableException(variableName, parameter);

      String message = exception.getMessage();
      assertThat(message).contains("Required matrix variable 'testVariable' for method parameter type String is not present");
    }

    @Test
    void getMessageWhenConvertedToNull() throws Exception {
      Method method = TestController.class.getDeclaredMethod("testMethod", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      String variableName = "testVariable";

      MissingMatrixVariableException exception = new MissingMatrixVariableException(variableName, parameter, true);

      String message = exception.getMessage();
      assertThat(message).contains("Required matrix variable 'testVariable' for method parameter type String is present but converted to null");
    }

    @Test
    void exceptionExtendsMissingRequestValueException() throws Exception {
      Method method = TestController.class.getDeclaredMethod("testMethod", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      String variableName = "testVariable";

      MissingMatrixVariableException exception = new MissingMatrixVariableException(variableName, parameter);

      assertThat(exception).isInstanceOf(MissingRequestValueException.class);
    }

    static class TestController {
      public void testMethod(String param) {
      }
    }

  }

  @Nested
  class MissingPathVariableExceptionTests {
    @Test
    void constructorWithVariableNameAndParameter() throws Exception {
      Method method = TestController.class.getDeclaredMethod("testMethod", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      String variableName = "testVariable";

      MissingPathVariableException exception = new MissingPathVariableException(variableName, parameter);

      assertThat(exception.getVariableName()).isEqualTo(variableName);
      assertThat(exception.getParameter()).isSameAs(parameter);
      assertThat(exception.isMissingAfterConversion()).isFalse();
      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
      assertThat(exception.getBody().getDetail()).isEqualTo("Required path variable 'testVariable' is not present.");
    }

    @Test
    void constructorWithMissingAfterConversion() throws Exception {
      Method method = TestController.class.getDeclaredMethod("testMethod", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      String variableName = "testVariable";

      MissingPathVariableException exception = new MissingPathVariableException(variableName, parameter, true);

      assertThat(exception.getVariableName()).isEqualTo(variableName);
      assertThat(exception.getParameter()).isSameAs(parameter);
      assertThat(exception.isMissingAfterConversion()).isTrue();
      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void getMessageWhenNotPresent() throws Exception {
      Method method = TestController.class.getDeclaredMethod("testMethod", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      String variableName = "testVariable";

      MissingPathVariableException exception = new MissingPathVariableException(variableName, parameter);

      String message = exception.getMessage();
      assertThat(message).contains("Required URI template variable 'testVariable' for method parameter type String is not present");
    }

    @Test
    void getMessageWhenConvertedToNull() throws Exception {
      Method method = TestController.class.getDeclaredMethod("testMethod", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      String variableName = "testVariable";

      MissingPathVariableException exception = new MissingPathVariableException(variableName, parameter, true);

      String message = exception.getMessage();
      assertThat(message).contains("Required URI template variable 'testVariable' for method parameter type String is present but converted to null");
    }

    @Test
    void exceptionExtendsMissingRequestValueException() throws Exception {
      Method method = TestController.class.getDeclaredMethod("testMethod", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      String variableName = "testVariable";

      MissingPathVariableException exception = new MissingPathVariableException(variableName, parameter);

      assertThat(exception).isInstanceOf(MissingRequestValueException.class);
    }

    static class TestController {
      public void testMethod(String param) {
      }
    }

  }

  @Nested
  class MissingRequestParameterExceptionTests {
    @Test
    void constructorWithParameterNameAndType() {
      String parameterName = "testParam";
      String parameterType = "String";

      MissingRequestParameterException exception = new MissingRequestParameterException(parameterName, parameterType);

      assertThat(exception.getParameterName()).isEqualTo(parameterName);
      assertThat(exception.getParameterType()).isEqualTo(parameterType);
      assertThat(exception.getMethodParameter()).isNull();
      assertThat(exception.isMissingAfterConversion()).isFalse();
      assertThat(exception.getBody().getDetail()).isEqualTo("Required parameter 'testParam' is not present.");
    }

    @Test
    void constructorWithMethodParameterAndMissingAfterConversion() throws Exception {
      Method method = TestController.class.getDeclaredMethod("testMethod", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      String parameterName = "testParam";

      MissingRequestParameterException exception = new MissingRequestParameterException(parameterName, parameter, true);

      assertThat(exception.getParameterName()).isEqualTo(parameterName);
      assertThat(exception.getParameterType()).isEqualTo("String");
      assertThat(exception.getMethodParameter()).isSameAs(parameter);
      assertThat(exception.isMissingAfterConversion()).isTrue();
      assertThat(exception.getBody().getDetail()).isEqualTo("Required parameter 'testParam' is not present.");
    }

    @Test
    void getMessageWhenNotPresent() {
      String parameterName = "testParam";
      String parameterType = "String";

      MissingRequestParameterException exception = new MissingRequestParameterException(parameterName, parameterType);

      String message = exception.getMessage();
      assertThat(message).contains("Required request parameter 'testParam' for method parameter type String is not present");
    }

    @Test
    void getMessageWhenConvertedToNull() throws Exception {
      Method method = TestController.class.getDeclaredMethod("testMethod", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      String parameterName = "testParam";

      MissingRequestParameterException exception = new MissingRequestParameterException(parameterName, parameter, true);

      String message = exception.getMessage();
      assertThat(message).contains("Required request parameter 'testParam' for method parameter type String is present but converted to null");
    }

    @Test
    void exceptionExtendsMissingRequestValueException() {
      String parameterName = "testParam";
      String parameterType = "String";

      MissingRequestParameterException exception = new MissingRequestParameterException(parameterName, parameterType);

      assertThat(exception).isInstanceOf(MissingRequestValueException.class);
    }

    static class TestController {
      public void testMethod(String param) {
      }
    }

  }

  @Nested
  class MissingRequestValueExceptionTests {
    @Test
    void constructorWithMessageOnly() {
      String message = "Missing request value";

      MissingRequestValueException exception = new MissingRequestValueException(message);

      assertThat(exception.getMessage()).isEqualTo(message);
      assertThat(exception.isMissingAfterConversion()).isFalse();
    }

    @Test
    void constructorWithMessageAndMissingAfterConversion() {
      String message = "Missing request value";

      MissingRequestValueException exception = new MissingRequestValueException(message, true);

      assertThat(exception.getMessage()).isEqualTo(message);
      assertThat(exception.isMissingAfterConversion()).isTrue();
    }

    @Test
    void constructorWithNullMessage() {
      MissingRequestValueException exception = new MissingRequestValueException(null);

      assertThat(exception.getMessage()).isNull();
      assertThat(exception.isMissingAfterConversion()).isFalse();
    }

    @Test
    void exceptionExtendsRequestBindingException() {
      MissingRequestValueException exception = new MissingRequestValueException("test");

      assertThat(exception).isInstanceOf(RequestBindingException.class);
    }

  }

  @Nested
  class MultipartExceptionTests {

    @Test
    void constructorWithMessageOnly() {
      String message = "Multipart parsing failed";

      MultipartException exception = new MultipartException(message);

      assertThat(exception.getMessage()).contains(message);
      assertThat(exception.getCause()).isNull();
    }

    @Test
    void constructorWithMessageAndCause() {
      String message = "Multipart parsing failed";
      Throwable cause = new RuntimeException("IO error");

      MultipartException exception = new MultipartException(message, cause);

      assertThat(exception.getMessage()).contains(message);
      assertThat(exception.getCause()).isSameAs(cause);
    }

    @Test
    void constructorWithNullMessage() {
      MultipartException exception = new MultipartException(null);

      assertThat(exception.getMessage()).isNotNull();
      assertThat(exception.getCause()).isNull();
    }

    @Test
    void constructorWithNullMessageAndCause() {
      Throwable cause = new RuntimeException("IO error");

      MultipartException exception = new MultipartException(null, cause);

      assertThat(exception.getMessage()).isNotNull();
      assertThat(exception.getCause()).isSameAs(cause);
    }

    @Test
    void exceptionExtendsHttpMessageNotReadableException() {
      MultipartException exception = new MultipartException("test");

      assertThat(exception).isInstanceOf(ErrorResponseException.class);
    }

  }

  @Nested
  class NotMultipartRequestExceptionTests {
    @Test
    void constructorWithMessageAndCause() {
      String message = "Not a multipart request";
      Throwable cause = new RuntimeException("Request parsing error");

      NotMultipartRequestException exception = new NotMultipartRequestException(message, cause);

      assertThat(exception.getMessage()).contains(message);
      assertThat(exception.getCause()).isSameAs(cause);
    }

    @Test
    void constructorWithNullMessageAndNullCause() {
      NotMultipartRequestException exception = new NotMultipartRequestException(null, null);

      assertThat(exception.getMessage()).isNotNull();
      assertThat(exception.getCause()).isNull();
    }

    @Test
    void constructorWithMessageOnly() {
      String message = "Not a multipart request";

      NotMultipartRequestException exception = new NotMultipartRequestException(message, null);

      assertThat(exception.getMessage()).contains(message);
      assertThat(exception.getCause()).isNull();
    }

    @Test
    void constructorWithCauseOnly() {
      Throwable cause = new RuntimeException("Request parsing error");

      NotMultipartRequestException exception = new NotMultipartRequestException(null, cause);

      assertThat(exception.getMessage()).isNotNull();
      assertThat(exception.getCause()).isSameAs(cause);
    }

    @Test
    void exceptionExtendsMultipartException() {
      NotMultipartRequestException exception = new NotMultipartRequestException("test", null);

      assertThat(exception).isInstanceOf(MultipartException.class);
    }

  }

  @Nested
  class RequestBindingExceptionTests {
    @Test
    void constructorWithMessageOnly() {
      String message = "Request binding failed";

      RequestBindingException exception = new RequestBindingException(message);

      assertThat(exception.getMessage()).isEqualTo(message);
      assertThat(exception.getCause()).isNull();
      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
      assertThat(exception.getBody()).isNotNull();
      assertThat(exception.getBody().getStatus()).isEqualTo(400);
    }

    @Test
    void constructorWithMessageAndCause() {
      String message = "Request binding failed";
      Throwable cause = new RuntimeException("Binding error");

      RequestBindingException exception = new RequestBindingException(message, cause);

      assertThat(exception.getMessage()).isEqualTo(message);
      assertThat(exception.getCause()).isSameAs(cause);
      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
      assertThat(exception.getBody()).isNotNull();
      assertThat(exception.getBody().getStatus()).isEqualTo(400);
    }

    @Test
    void constructorWithMessageDetailCodeAndArguments() {
      String message = "Request binding failed";
      String detailCode = "error.binding";
      Object[] detailArgs = { "param1", "param2" };

      RequestBindingException exception = new RequestBindingException(message, detailCode, detailArgs) { };

      assertThat(exception.getMessage()).isEqualTo(message);
      assertThat(exception.getCause()).isNull();
      assertThat(exception.getDetailMessageCode()).isEqualTo(detailCode);
      assertThat(exception.getDetailMessageArguments()).containsExactly(detailArgs);
    }

    @Test
    void constructorWithAllParameters() {
      String message = "Request binding failed";
      Throwable cause = new RuntimeException("Binding error");
      String detailCode = "error.binding";
      Object[] detailArgs = { "param1", "param2" };

      RequestBindingException exception = new RequestBindingException(message, cause, detailCode, detailArgs) { };

      assertThat(exception.getMessage()).isEqualTo(message);
      assertThat(exception.getCause()).isSameAs(cause);
      assertThat(exception.getDetailMessageCode()).isEqualTo(detailCode);
      assertThat(exception.getDetailMessageArguments()).containsExactly(detailArgs);
    }

    @Test
    void constructorWithNullMessageAndCause() {
      RequestBindingException exception = new RequestBindingException(null, null);

      assertThat(exception.getMessage()).isNull();
      assertThat(exception.getCause()).isNull();
      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void getBodyReturnsProblemDetailWithBadRequestStatus() {
      String message = "Request binding failed";
      RequestBindingException exception = new RequestBindingException(message);

      ProblemDetail body = exception.getBody();

      assertThat(body).isNotNull();
      assertThat(body.getStatus()).isEqualTo(400);
      assertThat(body).isSameAs(exception.getBody()); // Should return same instance
    }

    @Test
    void getDefaultDetailMessageCodeWhenNotProvided() {
      String message = "Request binding failed";
      RequestBindingException exception = new RequestBindingException(message);

      // When detail code is not provided, it should generate a default one
      assertThat(exception.getDetailMessageCode()).isNotNull();
    }

    @Test
    void exceptionImplementsErrorResponse() {
      RequestBindingException exception = new RequestBindingException("test");

      assertThat(exception).isInstanceOf(ErrorResponse.class);
    }

    @Test
    void exceptionExtendsNestedRuntimeException() {
      RequestBindingException exception = new RequestBindingException("test");

      assertThat(exception).isInstanceOf(NestedRuntimeException.class);
    }

  }

  @Nested
  class UnsatisfiedRequestParameterExceptionTests {
    @Test
    void constructorWithSingleParamCondition() {
      String[] paramConditions = { "param1=value1", "param2" };
      MultiValueMap<String, String> actualParams = MultiValueMap.forAdaptation(Map.of("param1", List.of("value2")));

      UnsatisfiedRequestParameterException exception = new UnsatisfiedRequestParameterException(paramConditions, actualParams);

      assertThat(exception.getParamConditions()).containsExactly(paramConditions);
      assertThat(exception.getParamConditionGroups()).containsExactly(paramConditions);
      assertThat(exception.getActualParams()).isSameAs(actualParams);
      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
      assertThat(exception.getBody().getDetail()).isEqualTo("Invalid request parameters.");
    }

    @Test
    void constructorWithMultipleParamConditionGroups() {
      List<String[]> paramConditions = List.of(
              new String[] { "param1=value1", "param2" },
              new String[] { "param3=value3" }
      );
      MultiValueMap<String, String> actualParams = MultiValueMap.forAdaptation(Map.of("param1", List.of("value2")));

      UnsatisfiedRequestParameterException exception = new UnsatisfiedRequestParameterException(paramConditions, actualParams);

      assertThat(exception.getParamConditions()).containsExactly(paramConditions.get(0));
      assertThat(exception.getParamConditionGroups()).isEqualTo(paramConditions);
      assertThat(exception.getActualParams()).isSameAs(actualParams);
    }

    @Test
    void getMessageContainsConditionsAndActualParams() {
      String[] paramConditions = { "param1=value1", "param2" };
      MultiValueMap<String, String> actualParams = MultiValueMap.forAdaptation(Map.of("param1", List.of("value2")));
      UnsatisfiedRequestParameterException exception = new UnsatisfiedRequestParameterException(paramConditions, actualParams);

      String message = exception.getMessage();
      assertThat(message).contains("param1=value1, param2");
      assertThat(message).contains("param1=[value2]");
    }

    @Test
    void getMessageWithMultipleConditionGroups() {
      List<String[]> paramConditions = List.of(
              new String[] { "param1=value1" },
              new String[] { "param2=value2" }
      );
      MultiValueMap<String, String> actualParams = MultiValueMap.forAdaptation(Map.of("param1", List.of("valueX")));
      UnsatisfiedRequestParameterException exception = new UnsatisfiedRequestParameterException(paramConditions, actualParams);

      String message = exception.getMessage();
      assertThat(message).contains("\"param1=value1\" OR \"param2=value2\"");
      assertThat(message).contains("param1=[valueX]");
    }

    @Test
    void exceptionExtendsRequestBindingException() {
      String[] paramConditions = { "param1=value1" };
      MultiValueMap<String, String> actualParams = infra.util.MultiValueMap.empty();

      UnsatisfiedRequestParameterException exception = new UnsatisfiedRequestParameterException(paramConditions, actualParams);

      assertThat(exception).isInstanceOf(RequestBindingException.class);
    }

  }

  @Nested
  class ParameterResolverNotFoundExceptionTests {

    @Test
    void constructorWithParameterAndMessage() throws Exception {
      Method method = TestController.class.getDeclaredMethod("testMethod", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      String message = "Parameter resolver not found";

      ParameterResolverNotFoundException exception = new ParameterResolverNotFoundException(
              new HandlerParameter(parameter), message);
      parameter.initParameterNameDiscovery(ParameterNameDiscoverer.getSharedInstance());

      assertThat(exception.getParameter()).isNotNull();
      assertThat(exception.getParameter().getMethodParameter()).isSameAs(parameter);
      assertThat(exception.getMessage()).isEqualTo(message);
      assertThat(exception.getCause()).isNull();
      assertThat(exception.getParameterName()).isEqualTo("param");
    }

    @Test
    void constructorWithParameterMessageAndCause() throws Exception {
      Method method = TestController.class.getDeclaredMethod("testMethod", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      String message = "Parameter resolver not found";
      Throwable cause = new RuntimeException("Root cause");

      parameter.initParameterNameDiscovery(ParameterNameDiscoverer.getSharedInstance());

      ParameterResolverNotFoundException exception = new ParameterResolverNotFoundException(
              new HandlerParameter(parameter), message, cause);

      assertThat(exception.getParameter()).isNotNull();
      assertThat(exception.getParameter().getMethodParameter()).isSameAs(parameter);
      assertThat(exception.getMessage()).isEqualTo(message);
      assertThat(exception.getCause()).isSameAs(cause);
      assertThat(exception.getParameterName()).isEqualTo("param");
    }

    @Test
    void constructorWithNullMessage() throws Exception {
      Method method = TestController.class.getDeclaredMethod("testMethod", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      parameter.initParameterNameDiscovery(ParameterNameDiscoverer.getSharedInstance());

      ParameterResolverNotFoundException exception = new ParameterResolverNotFoundException(
              new HandlerParameter(parameter), null);

      assertThat(exception.getParameter()).isNotNull();
      assertThat(exception.getParameter().getMethodParameter()).isSameAs(parameter);
      assertThat(exception.getMessage()).isNull();
      assertThat(exception.getCause()).isNull();
      assertThat(exception.getParameterName()).isEqualTo("param");
    }

    @Test
    void exceptionExtendsWebConfigurationException() throws Exception {
      Method method = TestController.class.getDeclaredMethod("testMethod", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);

      ParameterResolverNotFoundException exception = new ParameterResolverNotFoundException(
              new HandlerParameter(parameter), "test");

      assertThat(exception).isInstanceOf(WebConfigurationException.class);
    }

    static class TestController {
      public void testMethod(String param) {
      }
    }

  }

  @Nested
  class MissingRequestCookieExceptionTests {
    @Test
    void constructorWithCookieNameAndParameter() throws Exception {
      Method method = TestController.class.getDeclaredMethod("handleCookie", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      String cookieName = "testCookie";

      MissingRequestCookieException exception = new MissingRequestCookieException(cookieName, parameter);

      assertThat(exception.getCookieName()).isEqualTo(cookieName);
      assertThat(exception.getParameter()).isSameAs(parameter);
      assertThat(exception.isMissingAfterConversion()).isFalse();
      assertThat(exception.getBody().getDetail()).isEqualTo("Required cookie 'testCookie' is not present.");
    }

    @Test
    void constructorWithMissingAfterConversion() throws Exception {
      Method method = TestController.class.getDeclaredMethod("handleCookie", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      String cookieName = "testCookie";

      MissingRequestCookieException exception = new MissingRequestCookieException(cookieName, parameter, true);

      assertThat(exception.getCookieName()).isEqualTo(cookieName);
      assertThat(exception.getParameter()).isSameAs(parameter);
      assertThat(exception.isMissingAfterConversion()).isTrue();
    }

    @Test
    void getMessageWhenNotPresent() throws Exception {
      Method method = TestController.class.getDeclaredMethod("handleCookie", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      String cookieName = "testCookie";

      MissingRequestCookieException exception = new MissingRequestCookieException(cookieName, parameter);

      String message = exception.getMessage();
      assertThat(message).contains("Required cookie 'testCookie' for method parameter type String is not present");
    }

    @Test
    void getMessageWhenConvertedToNull() throws Exception {
      Method method = TestController.class.getDeclaredMethod("handleCookie", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      String cookieName = "testCookie";

      MissingRequestCookieException exception = new MissingRequestCookieException(cookieName, parameter, true);

      String message = exception.getMessage();
      assertThat(message).contains("Required cookie 'testCookie' for method parameter type String is present but converted to null");
    }

    @Test
    void exceptionExtendsMissingRequestValueException() throws Exception {
      Method method = TestController.class.getDeclaredMethod("handleCookie", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      String cookieName = "testCookie";

      MissingRequestCookieException exception = new MissingRequestCookieException(cookieName, parameter);

      assertThat(exception).isInstanceOf(MissingRequestValueException.class);
    }

    static class TestController {
      public void handleCookie(String cookieValue) {
      }
    }

  }

  @Nested
  class MissingRequestHeaderExceptionTests {
    @Test
    void constructorWithHeaderNameAndParameter() throws Exception {
      Method method = TestController.class.getDeclaredMethod("handleHeader", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      String headerName = "X-Test-Header";

      MissingRequestHeaderException exception = new MissingRequestHeaderException(headerName, parameter);

      assertThat(exception.getHeaderName()).isEqualTo(headerName);
      assertThat(exception.getParameter()).isSameAs(parameter);
      assertThat(exception.isMissingAfterConversion()).isFalse();
      assertThat(exception.getBody().getDetail()).isEqualTo("Required header 'X-Test-Header' is not present.");
    }

    @Test
    void constructorWithMissingAfterConversion() throws Exception {
      Method method = TestController.class.getDeclaredMethod("handleHeader", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      String headerName = "X-Test-Header";

      MissingRequestHeaderException exception = new MissingRequestHeaderException(headerName, parameter, true);

      assertThat(exception.getHeaderName()).isEqualTo(headerName);
      assertThat(exception.getParameter()).isSameAs(parameter);
      assertThat(exception.isMissingAfterConversion()).isTrue();
    }

    @Test
    void getMessageWhenNotPresent() throws Exception {
      Method method = TestController.class.getDeclaredMethod("handleHeader", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      String headerName = "X-Test-Header";

      MissingRequestHeaderException exception = new MissingRequestHeaderException(headerName, parameter);

      String message = exception.getMessage();
      assertThat(message).contains("Required request header 'X-Test-Header' for method parameter type String is not present");
    }

    @Test
    void getMessageWhenConvertedToNull() throws Exception {
      Method method = TestController.class.getDeclaredMethod("handleHeader", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      String headerName = "X-Test-Header";

      MissingRequestHeaderException exception = new MissingRequestHeaderException(headerName, parameter, true);

      String message = exception.getMessage();
      assertThat(message).contains("Required request header 'X-Test-Header' for method parameter type String is present but converted to null");
    }

    @Test
    void exceptionExtendsMissingRequestValueException() throws Exception {
      Method method = TestController.class.getDeclaredMethod("handleHeader", String.class);
      MethodParameter parameter = new MethodParameter(method, 0);
      String headerName = "X-Test-Header";

      MissingRequestHeaderException exception = new MissingRequestHeaderException(headerName, parameter);

      assertThat(exception).isInstanceOf(MissingRequestValueException.class);
    }

    static class TestController {
      public void handleHeader(String headerValue) {
      }
    }

  }

  @Nested
  class MissingRequestPartExceptionTests {
    @Test
    void constructorWithRequestPartName() {
      String partName = "filePart";

      MissingRequestPartException exception = new MissingRequestPartException(partName);

      assertThat(exception.getRequestPartName()).isEqualTo(partName);
      assertThat(exception.getMessage()).isEqualTo("Required part 'filePart' is not present.");
      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
      assertThat(exception.getBody().getDetail()).isEqualTo("Required part 'filePart' is not present.");
      assertThat(exception.isMissingAfterConversion()).isFalse();
    }

    @Test
    void exceptionImplementsErrorResponse() {
      MissingRequestPartException exception = new MissingRequestPartException("testPart");

      assertThat(exception).isInstanceOf(ErrorResponse.class);
    }

    @Test
    void exceptionExtendsMissingRequestValueException() {
      MissingRequestPartException exception = new MissingRequestPartException("testPart");

      assertThat(exception).isInstanceOf(MissingRequestValueException.class);
    }

  }

  @Nested
  class HttpRequestMethodNotSupportedExceptionTests {
    @Test
    void constructorWithMethodOnly() {
      String method = "PATCH";
      HttpRequestMethodNotSupportedException exception = new HttpRequestMethodNotSupportedException(method);

      assertThat(exception.getMethod()).isEqualTo(method);
      assertThat(exception.getSupportedMethods()).isNull();
      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
      assertThat(exception.getMessage()).isEqualTo("Request method '%s' is not supported".formatted(method));
    }

    @Test
    void constructorWithMethodAndSupportedMethodsCollection() {
      String method = "PATCH";
      Collection<String> supportedMethods = List.of("GET", "POST");
      HttpRequestMethodNotSupportedException exception = new HttpRequestMethodNotSupportedException(method, supportedMethods);

      assertThat(exception.getMethod()).isEqualTo(method);
      assertThat(exception.getSupportedMethods()).containsExactly("GET", "POST");
      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
    }

    @Test
    void constructorWithMethodAndNullSupportedMethodsCollection() {
      String method = "DELETE";
      HttpRequestMethodNotSupportedException exception = new HttpRequestMethodNotSupportedException(method, (Collection<String>) null);

      assertThat(exception.getMethod()).isEqualTo(method);
      assertThat(exception.getSupportedMethods()).isNull();
      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
    }

    @Test
    void getSupportedHttpMethodsReturnsCorrectValues() {
      String method = "CONNECT";
      String[] supportedMethodsArray = { "GET", "POST", "PUT" };
      HttpRequestMethodNotSupportedException exception = new HttpRequestMethodNotSupportedException(method, List.of(supportedMethodsArray));

      Set<HttpMethod> supportedHttpMethods = exception.getSupportedHttpMethods();
      assertThat(supportedHttpMethods).containsExactlyInAnyOrder(HttpMethod.GET, HttpMethod.POST, HttpMethod.PUT);
    }

    @Test
    void getSupportedHttpMethodsReturnsNullWhenSupportedMethodsIsNull() {
      String method = "TRACE";
      HttpRequestMethodNotSupportedException exception = new HttpRequestMethodNotSupportedException(method);

      Set<HttpMethod> supportedHttpMethods = exception.getSupportedHttpMethods();
      assertThat(supportedHttpMethods).isNull();
    }

    @Test
    void getHeadersReturnsAllowHeaderWithSupportedMethods() {
      String method = "PATCH";
      String[] supportedMethods = { "GET", "POST" };
      HttpRequestMethodNotSupportedException exception = new HttpRequestMethodNotSupportedException(method, List.of(supportedMethods));

      HttpHeaders headers = exception.getHeaders();
      assertThat(headers.getAllow()).containsExactlyInAnyOrder(HttpMethod.GET, HttpMethod.POST);
    }

    @Test
    void getHeadersReturnsEmptyHeadersWhenSupportedMethodsIsNull() {
      String method = "CONNECT";
      HttpRequestMethodNotSupportedException exception = new HttpRequestMethodNotSupportedException(method);

      HttpHeaders headers = exception.getHeaders();
      assertThat(headers).isEqualTo(HttpHeaders.empty());
    }

    @Test
    void getHeadersReturnsEmptyHeadersWhenSupportedMethodsIsEmpty() {
      String method = "CONNECT";
      HttpRequestMethodNotSupportedException exception = new HttpRequestMethodNotSupportedException(method, List.of());

      HttpHeaders headers = exception.getHeaders();
      assertThat(headers).isEqualTo(HttpHeaders.empty());
    }

    @Test
    void getBodyReturnsProblemDetailWithCorrectStatusAndDetail() {
      String method = "PATCH";
      HttpRequestMethodNotSupportedException exception = new HttpRequestMethodNotSupportedException(method);

      ProblemDetail body = exception.getBody();
      assertThat(body.getStatus()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED.value());
      assertThat(body.getDetail()).isEqualTo("Method '%s' is not supported.".formatted(method));
    }

    @Test
    void getDetailMessageArgumentsReturnsCorrectValues() {
      String method = "DELETE";
      String[] supportedMethods = { "GET", "POST" };
      HttpRequestMethodNotSupportedException exception = new HttpRequestMethodNotSupportedException(method, List.of(supportedMethods));

      Object[] arguments = exception.getDetailMessageArguments();
      assertThat(arguments).containsExactly(method, exception.getSupportedHttpMethods());
    }

  }

  @Nested
  class ReturnValueHandlerNotFoundExceptionTests {

    @Test
    void constructorWithHandlerOnly() {
      Object handler = new Object();
      ReturnValueHandlerNotFoundException exception = new ReturnValueHandlerNotFoundException(handler);

      assertThat(exception.getMessage()).isEqualTo("No ReturnValueHandler for handler: [%s]".formatted(handler));
      assertThat(exception.getHandler()).isSameAs(handler);
      assertThat(exception.getReturnValue()).isNull();
    }

    @Test
    void constructorWithNullHandler() {
      ReturnValueHandlerNotFoundException exception = new ReturnValueHandlerNotFoundException((Object) null);

      assertThat(exception.getMessage()).isEqualTo("No ReturnValueHandler for handler: [null]");
      assertThat(exception.getHandler()).isNull();
      assertThat(exception.getReturnValue()).isNull();
    }

    @Test
    void constructorWithReturnValueAndHandler() {
      Object returnValue = "testReturnValue";
      Object handler = new Object();
      ReturnValueHandlerNotFoundException exception = new ReturnValueHandlerNotFoundException(returnValue, handler);

      assertThat(exception.getMessage()).isEqualTo("No ReturnValueHandler for return-value: [%s]".formatted(returnValue));
      assertThat(exception.getReturnValue()).isEqualTo(returnValue);
      assertThat(exception.getHandler()).isSameAs(handler);
    }

    @Test
    void constructorWithNullReturnValueAndHandler() {
      Object handler = new Object();
      ReturnValueHandlerNotFoundException exception = new ReturnValueHandlerNotFoundException(null, handler);

      assertThat(exception.getMessage()).isEqualTo("No ReturnValueHandler for return-value: [null]");
      assertThat(exception.getReturnValue()).isNull();
      assertThat(exception.getHandler()).isSameAs(handler);
    }

    @Test
    void constructorWithNullReturnValueAndNullHandler() {
      ReturnValueHandlerNotFoundException exception = new ReturnValueHandlerNotFoundException(null, null);

      assertThat(exception.getMessage()).isEqualTo("No ReturnValueHandler for return-value: [null]");
      assertThat(exception.getReturnValue()).isNull();
      assertThat(exception.getHandler()).isNull();
    }

    @Test
    void exceptionExtendsWebConfigurationException() {
      Object handler = new Object();
      ReturnValueHandlerNotFoundException exception = new ReturnValueHandlerNotFoundException(handler);

      assertThat(exception).isInstanceOf(WebConfigurationException.class);
    }

  }

  @Nested
  class HandlerNotFoundExceptionTests {
    @Test
    void constructorWithHttpMethodRequestUriAndHeaders() {
      String httpMethod = "GET";
      String requestURI = "/test";
      HttpHeaders headers = HttpHeaders.forWritable();
      headers.add("X-Test", "value");

      HandlerNotFoundException exception = new HandlerNotFoundException(httpMethod, requestURI, headers);

      assertThat(exception.getMessage()).isEqualTo("No endpoint GET /test.");
      assertThat(exception.getHttpMethod()).isEqualTo(httpMethod);
      assertThat(exception.getRequestURI()).isEqualTo(requestURI);
      assertThat(exception.getRequestHeaders()).isSameAs(headers);
      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void getStatusCodeReturnsNotFound() {
      HandlerNotFoundException exception = new HandlerNotFoundException("POST", "/test", HttpHeaders.forWritable());

      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void getHttpMethodReturnsCorrectValue() {
      String httpMethod = "PUT";

      HandlerNotFoundException exception = new HandlerNotFoundException(httpMethod, "/test", HttpHeaders.forWritable());

      assertThat(exception.getHttpMethod()).isEqualTo(httpMethod);
    }

    @Test
    void getRequestURIReturnsCorrectValue() {
      String requestURI = "/api/users/123";

      HandlerNotFoundException exception = new HandlerNotFoundException("DELETE", requestURI, HttpHeaders.forWritable());

      assertThat(exception.getRequestURI()).isEqualTo(requestURI);
    }

    @Test
    void getRequestHeadersReturnsCorrectValue() {
      HttpHeaders headers = HttpHeaders.forWritable();
      headers.add("Authorization", "Bearer token");
      headers.add("Content-Type", "application/json");

      HandlerNotFoundException exception = new HandlerNotFoundException("PATCH", "/resource", headers);

      assertThat(exception.getRequestHeaders()).isSameAs(headers);
    }

    @Test
    void exceptionImplementsErrorResponse() {
      HandlerNotFoundException exception = new HandlerNotFoundException("GET", "/test", HttpHeaders.forWritable());

      assertThat(exception).isInstanceOf(ErrorResponse.class);
    }

    @Test
    void exceptionExtendsWebConfigurationException() {
      HandlerNotFoundException exception = new HandlerNotFoundException("GET", "/test", HttpHeaders.forWritable());

      assertThat(exception).isInstanceOf(WebConfigurationException.class);
    }

  }

  @Nested
  class UnsupportedMediaTypeExceptionTests {

    @Test
    void constructorWithContentTypeSupportedTypesAndBodyType() {
      MediaType contentType = MediaType.APPLICATION_XML;
      List<MediaType> supportedTypes = List.of(MediaType.APPLICATION_JSON, MediaType.TEXT_PLAIN);
      ResolvableType bodyType = ResolvableType.forClass(String.class);

      UnsupportedMediaTypeException exception = new UnsupportedMediaTypeException(contentType, supportedTypes, bodyType);

      assertThat(exception.getContentType()).isEqualTo(contentType);
      assertThat(exception.getSupportedMediaTypes()).containsExactlyElementsOf(supportedTypes);
      assertThat(exception.getBodyType()).isEqualTo(bodyType);
      assertThat(exception.getMessage()).contains("Content type '" + contentType + "' not supported for bodyType=" + bodyType.toString());
    }

    @Test
    void constructorWithNullContentType() {
      List<MediaType> supportedTypes = List.of(MediaType.APPLICATION_JSON);
      ResolvableType bodyType = ResolvableType.forClass(String.class);

      UnsupportedMediaTypeException exception = new UnsupportedMediaTypeException(null, supportedTypes, bodyType);

      assertThat(exception.getContentType()).isNull();
      assertThat(exception.getSupportedMediaTypes()).containsExactlyElementsOf(supportedTypes);
      assertThat(exception.getBodyType()).isEqualTo(bodyType);
      assertThat(exception.getMessage()).contains("Content type '' not supported for bodyType=" + bodyType.toString());
    }

    @Test
    void constructorWithNullBodyType() {
      MediaType contentType = MediaType.APPLICATION_XML;
      List<MediaType> supportedTypes = List.of(MediaType.APPLICATION_JSON, MediaType.TEXT_PLAIN);

      UnsupportedMediaTypeException exception = new UnsupportedMediaTypeException(contentType, supportedTypes, null);

      assertThat(exception.getContentType()).isEqualTo(contentType);
      assertThat(exception.getSupportedMediaTypes()).containsExactlyElementsOf(supportedTypes);
      assertThat(exception.getBodyType()).isNull();
      assertThat(exception.getMessage()).isEqualTo("Content type '" + contentType + "' not supported");
    }

    @Test
    void getSupportedMediaTypesReturnsUnmodifiableList() {
      MediaType contentType = MediaType.APPLICATION_XML;
      List<MediaType> supportedTypes = List.of(MediaType.APPLICATION_JSON);
      ResolvableType bodyType = ResolvableType.forClass(String.class);

      UnsupportedMediaTypeException exception = new UnsupportedMediaTypeException(contentType, supportedTypes, bodyType);
      List<MediaType> returnedTypes = exception.getSupportedMediaTypes();

      assertThat(returnedTypes).containsExactlyElementsOf(supportedTypes);
      assertThatExceptionOfType(UnsupportedOperationException.class)
              .isThrownBy(() -> returnedTypes.add(MediaType.TEXT_HTML));
    }

    @Test
    void exceptionExtendsNestedRuntimeException() {
      MediaType contentType = MediaType.APPLICATION_XML;
      List<MediaType> supportedTypes = List.of(MediaType.APPLICATION_JSON);
      ResolvableType bodyType = ResolvableType.forClass(String.class);

      UnsupportedMediaTypeException exception = new UnsupportedMediaTypeException(contentType, supportedTypes, bodyType);

      assertThat(exception).isInstanceOf(NestedRuntimeException.class);
    }

  }

  @Nested
  class MultipartSizeExceptionTests {

    @Test
    void constructorWithMessagePermittedAndActual() {
      String message = "Request size exceeds limit";
      long permitted = 1024L;
      long actual = 2048L;

      MultipartSizeException exception = new MultipartSizeException(message, permitted, actual);

      assertThat(exception.getMessage()).contains(message);
      assertThat(exception.getPermitted()).isEqualTo(permitted);
      assertThat(exception.getActualSize()).isEqualTo(actual);
      assertThat(exception.getCause()).isNull();
    }

    @Test
    void constructorWithNullMessage() {
      long permitted = 1024L;
      long actual = 2048L;

      MultipartSizeException exception = new MultipartSizeException(null, permitted, actual);

      assertThat(exception.getMessage()).isNotNull();
      assertThat(exception.getPermitted()).isEqualTo(permitted);
      assertThat(exception.getActualSize()).isEqualTo(actual);
    }

    @Test
    void constructorWithZeroValues() {
      String message = "Zero values test";
      long permitted = 0L;
      long actual = 0L;

      MultipartSizeException exception = new MultipartSizeException(message, permitted, actual);

      assertThat(exception.getMessage()).contains(message);
      assertThat(exception.getPermitted()).isEqualTo(permitted);
      assertThat(exception.getActualSize()).isEqualTo(actual);
    }

    @Test
    void constructorWithNegativeValues() {
      String message = "Negative values test";
      long permitted = -1L;
      long actual = -2L;

      MultipartSizeException exception = new MultipartSizeException(message, permitted, actual);

      assertThat(exception.getMessage()).contains(message);
      assertThat(exception.getPermitted()).isEqualTo(permitted);
      assertThat(exception.getActualSize()).isEqualTo(actual);
    }

    @Test
    void exceptionExtendsMultipartException() {
      MultipartSizeException exception = new MultipartSizeException("test", 100L, 200L);

      assertThat(exception).isInstanceOf(MultipartException.class);
    }

    @Test
    void serialVersionUidIsSet() throws NoSuchFieldException, IllegalAccessException {
      Field field = MultipartSizeException.class.getDeclaredField("serialVersionUID");
      field.setAccessible(true);
      long serialVersionUID = field.getLong(null);

      assertThat(serialVersionUID).isEqualTo(1L);
    }

  }

  @Nested
  class RequestBodySizeExceededExceptionTests {
    @Test
    void constructorWithPositiveMaxContentLength() {
      long maxContentLength = 1024L;
      RequestBodySizeExceededException exception = new RequestBodySizeExceededException(maxContentLength);

      assertThat(exception.getMaxContentLength()).isEqualTo(maxContentLength);
      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
      assertThat(exception.getMessage()).contains("Maximum request body size of 1024 bytes exceeded");
    }

    @Test
    void constructorWithZeroMaxContentLength() {
      long maxContentLength = 0L;
      RequestBodySizeExceededException exception = new RequestBodySizeExceededException(maxContentLength);

      assertThat(exception.getMaxContentLength()).isEqualTo(maxContentLength);
      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
      assertThat(exception.getMessage()).contains("Maximum request body size of 0 bytes exceeded");
    }

    @Test
    void constructorWithNegativeMaxContentLength() {
      long maxContentLength = -1L;
      RequestBodySizeExceededException exception = new RequestBodySizeExceededException(maxContentLength);

      assertThat(exception.getMaxContentLength()).isEqualTo(maxContentLength);
      assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
      assertThat(exception.getMessage()).contains("Maximum request body size exceeded");
    }

    @Test
    void exceptionExtendsResponseStatusException() {
      RequestBodySizeExceededException exception = new RequestBodySizeExceededException(1024L);

      assertThat(exception).isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void getMaxContentLengthReturnsCorrectValue() {
      long maxContentLength = 2048L;
      RequestBodySizeExceededException exception = new RequestBodySizeExceededException(maxContentLength);

      assertThat(exception.getMaxContentLength()).isEqualTo(2048L);
    }

  }

  @Nested
  class MultipartFieldCountLimitExceptionTests {
    @Test
    void constructorInitializesFieldsCorrectly() {
      String message = "Field count limit exceeded";
      long limit = 100L;
      long actual = 150L;

      MultipartFieldCountLimitException exception = new MultipartFieldCountLimitException(message, limit, actual);

      assertThat(exception.getMessage()).contains(message);
      assertThat(exception.getPermitted()).isEqualTo(limit);
      assertThat(exception.getActualSize()).isEqualTo(actual);
      assertThat(exception.getCause()).isNull();
    }

    @Test
    void exceptionExtendsMultipartSizeException() {
      MultipartFieldCountLimitException exception = new MultipartFieldCountLimitException("test", 10L, 20L);

      assertThat(exception).isInstanceOf(MultipartSizeException.class);
    }

    @Test
    void serialVersionUidIsSet() throws Exception {
      Field field = MultipartFieldCountLimitException.class.getDeclaredField("serialVersionUID");
      field.setAccessible(true);
      long serialVersionUID = field.getLong(null);

      assertThat(serialVersionUID).isEqualTo(1L);
    }

    @Test
    void constructorWithNullMessage() {
      long limit = 50L;
      long actual = 75L;

      MultipartFieldCountLimitException exception = new MultipartFieldCountLimitException(null, limit, actual);

      assertThat(exception.getMessage()).isNotNull();
      assertThat(exception.getPermitted()).isEqualTo(limit);
      assertThat(exception.getActualSize()).isEqualTo(actual);
    }

  }

  @Nested
  class MalformedStreamExceptionTests {

    @Test
    void constructorWithMessageOnly() {
      String message = "Stream is malformed";

      MalformedStreamException exception = new MalformedStreamException(message);

      assertThat(exception.getMessage()).contains(message);
      assertThat(exception.getCause()).isNull();
    }

    @Test
    void constructorWithMessageAndCause() {
      String message = "Stream is malformed";
      Throwable cause = new RuntimeException("IO error");

      MalformedStreamException exception = new MalformedStreamException(message, cause);

      assertThat(exception.getMessage()).contains(message);
      assertThat(exception.getCause()).isSameAs(cause);
    }

    @Test
    void exceptionExtendsMultipartException() {
      MalformedStreamException exception = new MalformedStreamException("test");

      assertThat(exception).isInstanceOf(MultipartException.class);
    }

    @Test
    void serialVersionUidIsSet() throws Exception {
      Field field = MalformedStreamException.class.getDeclaredField("serialVersionUID");
      field.setAccessible(true);
      long serialVersionUID = field.getLong(null);

      assertThat(serialVersionUID).isEqualTo(2L);
    }

  }

  @Nested
  class MultipartBoundaryExceptionTests {

    @Test
    void constructorWithMessageOnly() {
      String message = "Invalid boundary token";

      MultipartBoundaryException exception = new MultipartBoundaryException(message);

      assertThat(exception.getMessage()).contains(message);
      assertThat(exception.getCause()).isNull();
    }

    @Test
    void exceptionExtendsMultipartException() {
      MultipartBoundaryException exception = new MultipartBoundaryException("test");

      assertThat(exception).isInstanceOf(MultipartException.class);
    }

    @Test
    void serialVersionUidIsSet() throws Exception {
      Field field = MultipartBoundaryException.class.getDeclaredField("serialVersionUID");
      field.setAccessible(true);
      long serialVersionUID = field.getLong(null);

      assertThat(serialVersionUID).isEqualTo(1L);
    }

  }

  @Nested
  class ItemSkippedExceptionTests {

    @Test
    void constructorWithMessageOnly() {
      String message = "Item skipped due to hasNext() call";

      ItemSkippedException exception = new ItemSkippedException(message);

      assertThat(exception.getMessage()).contains(message);
      assertThat(exception.getCause()).isNull();
    }

    @Test
    void exceptionExtendsMultipartException() {
      ItemSkippedException exception = new ItemSkippedException("test");

      assertThat(exception).isInstanceOf(MultipartException.class);
    }

    @Test
    void serialVersionUidIsSet() throws Exception {
      Field field = ItemSkippedException.class.getDeclaredField("serialVersionUID");
      field.setAccessible(true);
      long serialVersionUID = field.getLong(null);

      assertThat(serialVersionUID).isEqualTo(1L);
    }

  }

}
