/*
 * Copyright 2002-present the original author or authors.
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

// Modifications Copyright 2017 - 2026 the TODAY authors.

package infra.web;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import infra.beans.testfixture.beans.TestBean;
import infra.context.MessageSourceResolvable;
import infra.context.support.StaticMessageSource;
import infra.core.MethodParameter;
import infra.core.i18n.LocaleContextHolder;
import infra.http.HttpHeaders;
import infra.http.HttpMethod;
import infra.http.HttpStatus;
import infra.http.MediaType;
import infra.http.ProblemDetail;
import infra.util.LinkedMultiValueMap;
import infra.util.MultiValueMap;
import infra.validation.BeanPropertyBindingResult;
import infra.validation.BindingResult;
import infra.web.async.AsyncRequestTimeoutException;
import infra.web.bind.MethodArgumentNotValidException;
import infra.web.bind.MissingMatrixVariableException;
import infra.web.bind.MissingPathVariableException;
import infra.web.bind.MissingRequestCookieException;
import infra.web.bind.MissingRequestHeaderException;
import infra.web.bind.MissingRequestParameterException;
import infra.web.bind.MissingRequestPartException;
import infra.web.bind.UnsatisfiedRequestParameterException;
import infra.web.server.InternalServerException;
import infra.web.server.MethodNotAllowedException;
import infra.web.server.ResponseStatusException;
import infra.web.server.UnsupportedMediaTypeStatusException;
import infra.web.util.BindErrorUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
class ErrorResponseExceptionTests {

  private final MethodParameter methodParameter =
          new MethodParameter(ResolvableMethod.on(getClass()).resolveMethod("handle"), 0);

  @Test
  void httpMediaTypeNotSupportedException() {
    Collection<MediaType> mediaTypes =
            Collections.unmodifiableCollection(List.of(MediaType.APPLICATION_JSON, MediaType.APPLICATION_CBOR));

    HttpMediaTypeNotSupportedException ex = new HttpMediaTypeNotSupportedException(
            MediaType.APPLICATION_XML, mediaTypes, HttpMethod.PATCH, "Custom message");

    assertStatus(ex, HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    assertDetail(ex, "Content-Type 'application/xml' is not supported.");
    assertDetailMessageCode(ex, null, new Object[] { ex.getContentType(), ex.getSupportedMediaTypes() });

    HttpHeaders headers = ex.getHeaders();
    assertThat(headers.getAccept()).isEqualTo(new ArrayList<>(mediaTypes));
    assertThat(headers.getAcceptPatch()).isEqualTo(new ArrayList<>(mediaTypes));
  }

  @Test
  void httpMediaTypeNotSupportedExceptionWithParseError() {

    ErrorResponse ex = new HttpMediaTypeNotSupportedException(
            "Could not parse Accept header: Invalid mime type \"foo\": does not contain '/'");

    assertStatus(ex, HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    assertDetail(ex, "Could not parse Content-Type.");
    assertDetailMessageCode(ex, "parseError", null);

    assertThat(ex.getHeaders().isEmpty()).isTrue();
  }

  @Test
  void httpMediaTypeNotAcceptableException() {
    Collection<MediaType> mediaTypes =
            Collections.unmodifiableCollection(List.of(MediaType.APPLICATION_JSON, MediaType.APPLICATION_CBOR));

    HttpMediaTypeNotAcceptableException ex = new HttpMediaTypeNotAcceptableException(mediaTypes);

    assertStatus(ex, HttpStatus.NOT_ACCEPTABLE);
    assertDetail(ex, "Acceptable representations: [application/json, application/cbor].");
    assertDetailMessageCode(ex, null, new Object[] { ex.getSupportedMediaTypes() });

    assertThat(ex.getHeaders().size()).isEqualTo(1);
    assertThat(ex.getHeaders().getAccept()).isEqualTo(new ArrayList<>(mediaTypes));
  }

  @Test
  void httpMediaTypeNotAcceptableExceptionWithParseError() {

    ErrorResponse ex = new HttpMediaTypeNotAcceptableException(
            "Could not parse Accept header: Invalid mime type \"foo\": does not contain '/'");

    assertStatus(ex, HttpStatus.NOT_ACCEPTABLE);
    assertDetail(ex, "Could not parse Accept header.");
    assertDetailMessageCode(ex, "parseError", null);

    assertThat(ex.getHeaders().isEmpty()).isTrue();
  }

  @Test
  void asyncRequestTimeoutException() {

    ErrorResponse ex = new AsyncRequestTimeoutException();
    assertDetailMessageCode(ex, null, null);

    assertStatus(ex, HttpStatus.SERVICE_UNAVAILABLE);
    assertDetail(ex, null);
    assertThat(ex.getHeaders().isEmpty()).isTrue();
  }

  @Test
  void httpRequestMethodNotSupportedException() {

    HttpRequestMethodNotSupportedException ex =
            new HttpRequestMethodNotSupportedException("PUT", Arrays.asList("GET", "POST"));

    assertStatus(ex, HttpStatus.METHOD_NOT_ALLOWED);
    assertDetail(ex, "Method 'PUT' is not supported.");
    assertDetailMessageCode(ex, null, new Object[] { ex.getMethod(), ex.getSupportedHttpMethods() });

    assertThat(ex.getHeaders().size()).isEqualTo(1);
    assertThat(ex.getHeaders().getAllow()).containsExactly(HttpMethod.GET, HttpMethod.POST);
  }

  @Test
  void missingRequestHeaderException() {

    MissingRequestHeaderException ex = new MissingRequestHeaderException("Authorization", this.methodParameter);

    assertStatus(ex, HttpStatus.BAD_REQUEST);
    assertDetail(ex, "Required header 'Authorization' is not present.");
    assertDetailMessageCode(ex, null, new Object[] { ex.getHeaderName() });

    assertThat(ex.getHeaders().isEmpty()).isTrue();
  }

  @Test
  void missingRequestParameterException() {
    MissingRequestParameterException ex = new MissingRequestParameterException("query", "String");

    assertStatus(ex, HttpStatus.BAD_REQUEST);
    assertDetail(ex, "Required parameter 'query' is not present.");
    assertDetailMessageCode(ex, null, new Object[] { ex.getParameterName() });

    assertThat(ex.getHeaders().isEmpty()).isTrue();
  }

  @Test
  void missingMatrixVariableException() {

    MissingMatrixVariableException ex = new MissingMatrixVariableException("region", this.methodParameter);

    assertStatus(ex, HttpStatus.BAD_REQUEST);
    assertDetail(ex, "Required path parameter 'region' is not present.");
    assertDetailMessageCode(ex, null, new Object[] { ex.getVariableName() });

    assertThat(ex.getHeaders().isEmpty()).isTrue();
  }

  @Test
  void missingPathVariableException() {

    MissingPathVariableException ex = new MissingPathVariableException("id", this.methodParameter);

    assertStatus(ex, HttpStatus.INTERNAL_SERVER_ERROR);
    assertDetail(ex, "Required path variable 'id' is not present.");
    assertDetailMessageCode(ex, null, new Object[] { ex.getVariableName() });

    assertThat(ex.getHeaders().isEmpty()).isTrue();
  }

  @Test
  void missingRequestCookieException() {

    MissingRequestCookieException ex = new MissingRequestCookieException("oreo", this.methodParameter);

    assertStatus(ex, HttpStatus.BAD_REQUEST);
    assertDetail(ex, "Required cookie 'oreo' is not present.");
    assertDetailMessageCode(ex, null, new Object[] { ex.getCookieName() });

    assertThat(ex.getHeaders().isEmpty()).isTrue();
  }

  @Test
  void unsatisfiedRequestParameterException() {
    LinkedMultiValueMap<String, String> copied = MultiValueMap.copyOf(Collections.singletonMap("q", List.of("1")));
    UnsatisfiedRequestParameterException ex = new UnsatisfiedRequestParameterException(new String[] { "foo=bar", "bar=baz" }, copied);

    assertStatus(ex, HttpStatus.BAD_REQUEST);
    assertDetail(ex, "Invalid request parameters.");
    assertDetailMessageCode(ex, null, new Object[] { List.of("\"foo=bar, bar=baz\"") });

    assertThat(ex.getHeaders().isEmpty()).isTrue();
  }

  @Test
  void missingRequestPartException() {
    MissingRequestPartException ex = new MissingRequestPartException("file");

    assertStatus(ex, HttpStatus.BAD_REQUEST);
    assertDetail(ex, "Required part 'file' is not present.");
    assertDetailMessageCode(ex, null, new Object[] { ex.getRequestPartName() });

    assertThat(ex.getHeaders().isEmpty()).isTrue();
  }

  @Test
  void methodArgumentNotValidException() {

    ValidationTestHelper testHelper = new ValidationTestHelper(MethodArgumentNotValidException.class);
    BindingResult result = testHelper.bindingResult();

    MethodArgumentNotValidException ex = new MethodArgumentNotValidException(this.methodParameter, result);

    assertStatus(ex, HttpStatus.BAD_REQUEST);
    assertDetail(ex, "Invalid request content.");
    testHelper.assertMessages(ex, ex.getAllErrors());

    assertThat(ex.getHeaders().isEmpty()).isTrue();
  }

//  @Test
//  void handlerMethodValidationException() {
//    MethodValidationResult result = mock(MethodValidationResult.class);
//    when(result.isForReturnValue()).thenReturn(false);
//    HandlerMethodValidationException ex = new HandlerMethodValidationException(result);
//
//    assertStatus(ex, HttpStatus.BAD_REQUEST);
//    assertDetail(ex, "Validation failure");
//
//    reset(result);
//    when(result.isForReturnValue()).thenReturn(true);
//    ex = new HandlerMethodValidationException(result);
//
//    assertStatus(ex, HttpStatus.INTERNAL_SERVER_ERROR);
//    assertDetail(ex, "Validation failure");
//  }

  @Test
  void unsupportedMediaTypeStatusException() {

    List<MediaType> mediaTypes =
            Arrays.asList(MediaType.APPLICATION_JSON, MediaType.APPLICATION_CBOR);

    UnsupportedMediaTypeStatusException ex = new UnsupportedMediaTypeStatusException(
            MediaType.APPLICATION_XML, mediaTypes, HttpMethod.PATCH);

    assertStatus(ex, HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    assertDetail(ex, "Content-Type 'application/xml' is not supported.");
    assertDetailMessageCode(ex, null, new Object[] { ex.getContentType(), ex.getSupportedMediaTypes() });

    HttpHeaders headers = ex.getHeaders();
    assertThat(headers.getAccept()).isEqualTo(mediaTypes);
    assertThat(headers.getAcceptPatch()).isEqualTo(mediaTypes);
  }

  @Test
  void unsupportedMediaTypeStatusExceptionWithParseError() {

    ErrorResponse ex = new UnsupportedMediaTypeStatusException(
            "Could not parse Accept header: Invalid mime type \"foo\": does not contain '/'");

    assertStatus(ex, HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    assertDetail(ex, "Could not parse Content-Type.");
    assertDetailMessageCode(ex, "parseError", null);

    assertThat(ex.getHeaders().isEmpty()).isTrue();
  }

  @Test
  void notAcceptableStatusException() {

    List<MediaType> mediaTypes = Arrays.asList(MediaType.APPLICATION_JSON, MediaType.APPLICATION_CBOR);
    infra.web.server.NotAcceptableStatusException ex = new infra.web.server.NotAcceptableStatusException(mediaTypes);

    assertStatus(ex, HttpStatus.NOT_ACCEPTABLE);
    assertDetail(ex, "Acceptable representations: [application/json, application/cbor].");
    assertDetailMessageCode(ex, null, new Object[] { ex.getSupportedMediaTypes() });

    assertThat(ex.getHeaders().size()).isEqualTo(1);
    assertThat(ex.getHeaders().getAccept()).isEqualTo(mediaTypes);
  }

  @Test
  void notAcceptableStatusExceptionWithParseError() {

    ErrorResponse ex = new infra.web.server.NotAcceptableStatusException(
            "Could not parse Accept header: Invalid mime type \"foo\": does not contain '/'");

    assertStatus(ex, HttpStatus.NOT_ACCEPTABLE);
    assertDetail(ex, "Could not parse Accept header.");
    assertDetailMessageCode(ex, "parseError", null);

    assertThat(ex.getHeaders().isEmpty()).isTrue();
  }

  @Test
  void serverErrorException() {

    InternalServerException ex = new InternalServerException("Failure", null);

    assertStatus(ex, HttpStatus.INTERNAL_SERVER_ERROR);
    assertDetail(ex, "Failure");
//    assertDetailMessageCode(ex, null, new Object[] { ex.getReason() });

    assertThat(ex.getHeaders().isEmpty()).isTrue();
  }

//  @Test
//  void missingRequestValueException() {
//
//    MissingRequestValueException ex =
//            new MissingRequestValueException("foo", false, "header", this.methodParameter);
//
//    assertStatus(ex, HttpStatus.BAD_REQUEST);
//    assertDetail(ex, "Required header 'foo' is not present.");
//    assertDetailMessageCode(ex, null, new Object[] { ex.getLabel(), ex.getName() });
//
//    assertThat(ex.getHeaders().isEmpty()).isTrue();
//  }

  @Test
  void methodNotAllowedException() {

    List<HttpMethod> supportedMethods = Arrays.asList(HttpMethod.GET, HttpMethod.POST);
    MethodNotAllowedException ex = new MethodNotAllowedException(HttpMethod.PUT, supportedMethods);

    assertStatus(ex, HttpStatus.METHOD_NOT_ALLOWED);
    assertDetail(ex, "Supported methods: [GET, POST]");
    assertDetailMessageCode(ex, null, new Object[] { ex.getHttpMethod(), supportedMethods });

    assertThat(ex.getHeaders().size()).isEqualTo(1);
    assertThat(ex.getHeaders().getAllow()).containsExactly(HttpMethod.GET, HttpMethod.POST);
  }

  @Test
  void methodNotAllowedExceptionWithoutSupportedMethods() {

    MethodNotAllowedException ex = new MethodNotAllowedException(HttpMethod.PUT, Collections.emptyList());

    assertStatus(ex, HttpStatus.METHOD_NOT_ALLOWED);
    assertDetail(ex, "Request method 'PUT' is not supported.");
    assertDetailMessageCode(ex, null, new Object[] { ex.getHttpMethod(), Collections.emptyList() });

    assertThat(ex.getHeaders().isEmpty()).isTrue();
  }

  @Test
  void responseStatusException() {

    Locale locale = Locale.UK;
    LocaleContextHolder.setLocale(locale);

    try {
      String reason = "bad.request";
      String message = "Breaking Bad Request";
      StaticMessageSource messageSource = new StaticMessageSource();
      messageSource.addMessage(reason, locale, message);

      ResponseStatusException ex = new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);

      ProblemDetail problemDetail = ex.updateAndGetBody(messageSource, locale);
      assertThat(problemDetail.getDetail()).isEqualTo(message);
    }
    finally {
      LocaleContextHolder.resetLocaleContext();
    }
  }

  @Test  // gh-36984
  void responseStatusExceptionCustomReason() {
    Locale locale = Locale.UK;
    LocaleContextHolder.setLocale(locale);

    try {
      String reason = "bad.request";
      String message = "Breaking Bad Request";
      StaticMessageSource messageSource = new StaticMessageSource();
      messageSource.addMessage(reason, locale, message);

      String customReason = "my custom reason";
      ResponseStatusException ex = new ResponseStatusException(HttpStatus.BAD_REQUEST, customReason);

      ProblemDetail problemDetail = ex.updateAndGetBody(messageSource, locale);
      assertThat(problemDetail.getDetail()).isEqualTo(customReason);
    }
    finally {
      LocaleContextHolder.resetLocaleContext();
    }
  }

  private void assertStatus(ErrorResponse ex, HttpStatus status) {
    ProblemDetail body = ex.getBody();
    assertThat(ex.getStatusCode()).isEqualTo(status);
    assertThat(body.getStatus()).isEqualTo(status.value());
    assertThat(body.getTitle()).isEqualTo(status.getReasonPhrase());
  }

  private void assertDetail(ErrorResponse ex, @Nullable String detail) {
    if (detail != null) {
      assertThat(ex.getBody().getDetail()).isEqualTo(detail);
    }
    else {
      assertThat(ex.getBody().getDetail()).isNull();
    }
  }

  private void assertDetailMessageCode(
          ErrorResponse ex, @Nullable String suffix, @Nullable Object[] arguments) {

    assertThat(ex.getDetailMessageCode())
            .isEqualTo(ErrorResponse.getDefaultDetailMessageCode(((Exception) ex).getClass(), suffix));

    if (arguments != null) {
      assertThat(ex.getDetailMessageArguments()).containsExactlyElementsOf(List.of(arguments));
    }
    else {
      assertThat(ex.getDetailMessageArguments()).isNull();
    }
  }

  @SuppressWarnings("unused")
  private void handle(String arg) { }

  private static class ValidationTestHelper {

    private final BindingResult bindingResult;

    private final StaticMessageSource messageSource = new StaticMessageSource();

    public ValidationTestHelper(Class<? extends ErrorResponse> exceptionType) {

      this.bindingResult = new BeanPropertyBindingResult(new TestBean(), "myBean");
      this.bindingResult.reject("bean.invalid.A", "Invalid bean message");
      this.bindingResult.reject("bean.invalid.B");
      this.bindingResult.rejectValue("name", "name.required", "must be provided");
      this.bindingResult.rejectValue("age", "age.min");

      String code = "problemDetail." + exceptionType.getName();
      this.messageSource.addMessage(code, Locale.UK, "Failed because {0}. Also because {1}");
      this.messageSource.addMessage("bean.invalid.A", Locale.UK, "Bean A message");
      this.messageSource.addMessage("bean.invalid.B", Locale.UK, "Bean B message");
      this.messageSource.addMessage("name.required", Locale.UK, "name is required");
      this.messageSource.addMessage("age.min", Locale.UK, "age is below minimum");
    }

    public BindingResult bindingResult() {
      return this.bindingResult;
    }

    private void assertMessages(ErrorResponse ex, List<? extends MessageSourceResolvable> errors) {

      String message = this.messageSource.getMessage(
              ex.getDetailMessageCode(), ex.getDetailMessageArguments(), Locale.UK);

      assertThat(message).isEqualTo(
              "Failed because Invalid bean message, and bean.invalid.B.myBean. " +
                      "Also because name: must be provided, and age: age.min.myBean.age");

      message = this.messageSource.getMessage(
              ex.getDetailMessageCode(), ex.getDetailMessageArguments(this.messageSource, Locale.UK), Locale.UK);

      assertThat(message).isEqualTo(
              "Failed because Bean A message, and Bean B message. " +
                      "Also because name is required, and age is below minimum");

      assertThat(BindErrorUtils.resolve(errors, this.messageSource, Locale.UK)).hasSize(4)
              .containsValues("Bean A message", "Bean B message", "name is required", "age is below minimum");
    }

  }

}
