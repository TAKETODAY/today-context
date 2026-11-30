package infra.http.service.invoker;

import org.jspecify.annotations.Nullable;
import org.reactivestreams.Publisher;

import java.lang.reflect.Method;
import java.lang.reflect.Type;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.function.Function;

import infra.core.GenericTypeResolver;
import infra.core.MethodParameter;
import infra.core.ParameterizedTypeReference;
import infra.core.ReactiveAdapter;
import infra.core.ReactiveAdapterRegistry;
import infra.http.HttpHeaders;
import infra.http.ResponseEntity;
import infra.util.Assert;
import infra.util.ClassUtils;
import infra.util.Feature;
import infra.util.concurrent.Future;
import reactor.core.publisher.Flux;

import static infra.util.FeatureDetector.isPresent;

/**
 * Factory for creating request executions with HTTP exchange adapters.
 *
 * @author <a href="https://github.com/TAKETODAY">TAKETODAY</a>
 * @since 1.0
 */
final class HttpExchangeAdapterExecutionFactory implements RequestExecutionFactory<HttpRequestValues> {

  private final HttpExchangeAdapter exchangeAdapter;

  private final boolean isReactorAdapter;

  public HttpExchangeAdapterExecutionFactory(HttpExchangeAdapter exchangeAdapter) {
    this.exchangeAdapter = exchangeAdapter;
    this.isReactorAdapter = isPresent(Feature.REACTOR) && exchangeAdapter instanceof ReactorHttpExchangeAdapter;
  }

  @Override
  public RequestExecution<HttpRequestValues> createRequestExecution(Class<?> serviceType, Method method) {
    RequestExecution<HttpRequestValues> responseFunction = null;
    if (isReactorAdapter) {
      responseFunction = ReactorExchangeRequestExecution.create((ReactorHttpExchangeAdapter) exchangeAdapter, serviceType, method);
    }

    if (responseFunction == null) {
      responseFunction = createRequestExecution(exchangeAdapter, serviceType, method);
    }

    return method.getReturnType() == Optional.class
            ? new WrapOptionalExecutionDecorator<>(responseFunction)
            : responseFunction;
  }

  @Override
  public HttpRequestValues.Builder createBuilder() {
    return isReactorAdapter ? ReactiveHttpRequestValues.builder() : HttpRequestValues.builder();
  }

  @Override
  public boolean supportsRequestAttributes() {
    return exchangeAdapter.supportsRequestAttributes();
  }

  /**
   * Create the {@code RequestExecution} that matches the method return type.
   */
  private static RequestExecution<HttpRequestValues> createRequestExecution(HttpExchangeAdapter client, Class<?> serviceType, Method method) {
    MethodParameter param = returnType(serviceType, method);

    Class<?> returnType = param.getParameterType();
    if (isAsync(returnType)) {
      RequestExecution<HttpRequestValues> function = createResponseFunctionAsync(client, method, param);
      if (CompletionStage.class.isAssignableFrom(returnType)) {
        return request -> {
          Future<?> result = (Future<?>) function.execute(request);
          return result.toCompletableFuture();  // result non-null
        };
      }
      return function;
    }

    RequestExecution<HttpRequestValues> requestExecution = client.createRequestExecution(method, param, false);
    if (requestExecution != null) {
      return requestExecution;
    }

    if (ClassUtils.isVoidType(returnType)) {
      return request -> {
        client.exchange(request);
        return null;
      };
    }
    else if (returnType == HttpHeaders.class) {
      return client::exchangeForHeaders;
    }
    else if (returnType == ResponseEntity.class) {
      MethodParameter bodyParam = param.nested();
      if (bodyParam.getNestedParameterType().equals(Void.class)) {
        return client::exchangeForBodilessEntity;
      }
      else {
        Type type = bodyParam.getNestedGenericParameterType();
        var bodyTypeRef = ParameterizedTypeReference.forType(GenericTypeResolver.resolveType(type, serviceType));
        return request -> client.exchangeForEntity(request, bodyTypeRef);
      }
    }

    var sharedRegistry = ReactiveAdapterRegistry.getSharedInstance();
    ReactiveAdapter returnAdapter = sharedRegistry.getAdapter(returnType);
    if (returnAdapter != null) {
      ReactiveAdapter reactiveAdapter = sharedRegistry.getAdapter(Future.class);
      // Future reactive adapter
      if (reactiveAdapter == null) {
        throw new IllegalStateException("Return type: '%s' reactive adapter not found".formatted(Future.class.getName()));
      }
      RequestExecution<HttpRequestValues> responseFunction = createResponseFunctionAsync(client, method, param.nested());
      return request -> returnAdapter.fromPublisher(reactiveAdapter.toPublisher(responseFunction.execute(request)));
    }

    Type type = param.getNestedGenericParameterType();
    var bodyTypeRef = ParameterizedTypeReference.forType(GenericTypeResolver.resolveType(type, serviceType));
    return request -> client.exchangeForBody(request, bodyTypeRef);
  }

  private static boolean isAsync(Class<?> parameterType) {
    return java.util.concurrent.Future.class == parameterType || Future.class == parameterType
            || CompletionStage.class == parameterType || CompletableFuture.class == parameterType;
  }

  private static RequestExecution<HttpRequestValues> createResponseFunctionAsync(HttpExchangeAdapter client, Method method, MethodParameter param) {
    RequestExecution<HttpRequestValues> requestExecution = client.createRequestExecution(method, param, true);
    if (requestExecution != null) {
      return requestExecution;
    }

    Class<?> paramType = param.getNestedParameterType();
    if (ClassUtils.isVoidType(paramType)) {
      // Future<Void> auto close response
      return client::exchangeAsyncVoid;
    }

    if (paramType == HttpHeaders.class) {
      // Future<HttpHeaders>
      return request -> client.exchangeForBodilessEntityAsync(request)
              .map(ResponseEntity::headers);
    }
    else if (paramType == ResponseEntity.class) {
      MethodParameter bodyParam = param.nested();
      if (bodyParam.getNestedParameterType().equals(Void.class)) {
        // Future<ResponseEntity<Void>>
        return client::exchangeForBodilessEntityAsync;
      }
      else {
        // Future<ResponseEntity<T>>
        var bodyTypeRef = ParameterizedTypeReference.forType(bodyParam.getNestedGenericParameterType());
        return request -> client.exchangeForEntityAsync(request, bodyTypeRef);
      }
    }
    else {
      // Future<T>, Future<List<T>>
      var bodyTypeRef = ParameterizedTypeReference.forType(param.getNestedGenericParameterType());
      return request -> client.exchangeAsyncBody(request, bodyTypeRef);
    }
  }

  private static MethodParameter returnType(Class<?> serviceType, Method method) {
    MethodParameter param = new MethodParameter(method, -1).withContainingClass(serviceType).nestedIfOptional();
    if (isAsync(param.getParameterType())) {
      param = param.nested();
    }
    return param;
  }

  /**
   * {@link RequestExecution} for {@link ReactorHttpExchangeAdapter}.
   */
  private record ReactorExchangeRequestExecution(Function<HttpRequestValues, Publisher<?>> responseFunction,
                                                 ReactiveAdapter returnTypeAdapter) implements RequestExecution<HttpRequestValues> {

    @Override
    public Object execute(HttpRequestValues requestValues) {
      Publisher<?> responsePublisher = responseFunction.apply(requestValues);
      return returnTypeAdapter.fromPublisher(responsePublisher);
    }

    /**
     * Create the {@code RequestExecution} that matches the method return type.
     */
    @Nullable
    public static RequestExecution<HttpRequestValues> create(ReactorHttpExchangeAdapter client, Class<?> serviceType, Method method) {
      MethodParameter returnParam = new MethodParameter(method, -1).withContainingClass(serviceType);

      RequestExecution<HttpRequestValues> execution = client.createRequestExecution(method, returnParam, false);
      if (execution != null) {
        return execution;
      }

      Class<?> returnType = returnParam.getParameterType();
      ReactiveAdapter reactiveAdapter = client.getReactiveAdapterRegistry().getAdapter(returnType);
      if (reactiveAdapter == null) {
        return null;
      }
      MethodParameter actualParam = returnParam.nested();
      Class<?> actualType = actualParam.getNestedParameterType();

      Function<HttpRequestValues, Publisher<?>> responseFunction;
      if (ClassUtils.isVoidType(actualType)) {
        responseFunction = client::exchangeForMono;
      }
      else if (reactiveAdapter.isNoValue()) {
        responseFunction = client::exchangeForMono;
      }
      else if (actualType == HttpHeaders.class) {
        responseFunction = client::exchangeForHeadersMono;
      }
      else if (actualType == ResponseEntity.class) {
        MethodParameter bodyParam = actualParam.nested();
        Class<?> bodyType = bodyParam.getNestedParameterType();
        if (bodyType.equals(Void.class)) {
          responseFunction = client::exchangeForBodilessEntityMono;
        }
        else {
          ReactiveAdapter bodyAdapter = client.getReactiveAdapterRegistry().getAdapter(bodyType);
          responseFunction = initResponseEntityFunction(client, bodyParam, bodyAdapter, serviceType);
        }
      }
      else {
        responseFunction = initBodyFunction(client, actualParam, reactiveAdapter, serviceType);
      }

      return new ReactorExchangeRequestExecution(responseFunction, reactiveAdapter);
    }

    @SuppressWarnings("NullAway")
    private static Function<HttpRequestValues, Publisher<?>> initResponseEntityFunction(
            ReactorHttpExchangeAdapter client, MethodParameter methodParam,
            @Nullable ReactiveAdapter reactiveAdapter, Class<?> serviceType) {

      if (reactiveAdapter == null) {
        Type type = methodParam.getNestedGenericParameterType();
        Type resolvedType = GenericTypeResolver.resolveType(type, serviceType);
        return request -> client.exchangeForEntityMono(
                request, ParameterizedTypeReference.forType(resolvedType));
      }

      Assert.isTrue(reactiveAdapter.isMultiValue(),
              "ResponseEntity body must be a concrete value or a multi-value Publisher");

      ParameterizedTypeReference<?> bodyType =
              ParameterizedTypeReference.forType(methodParam.nested().getNestedGenericParameterType());

      // Shortcut for Flux
      if (reactiveAdapter.getReactiveType().equals(Flux.class)) {
        return request -> client.exchangeForEntityFlux(request, bodyType);
      }

      return request -> client.exchangeForEntityFlux(request, bodyType)
              .map(entity -> {
                Flux<?> entityBody = entity.getBody();
                Assert.state(entityBody != null, "Entity body is required");
                Object body = reactiveAdapter.fromPublisher(entityBody);
                return new ResponseEntity<>(body, entity.getHeaders(), entity.getStatusCode());
              });
    }

    private static Function<HttpRequestValues, Publisher<?>> initBodyFunction(
            ReactorHttpExchangeAdapter client, MethodParameter methodParam,
            ReactiveAdapter reactiveAdapter, Class<?> serviceType) {

      ParameterizedTypeReference<?> bodyType =
              ParameterizedTypeReference.forType(GenericTypeResolver.resolveType(
                      methodParam.getNestedGenericParameterType(), serviceType));

      return reactiveAdapter.isMultiValue()
              ? request -> client.exchangeForBodyFlux(request, bodyType)
              : request -> client.exchangeForBodyMono(request, bodyType);
    }
  }

}
