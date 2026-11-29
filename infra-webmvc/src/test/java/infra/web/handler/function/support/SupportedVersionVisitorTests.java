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

package infra.web.handler.function.support;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import infra.http.MediaType;
import infra.web.accept.DefaultApiVersionStrategy;
import infra.web.handler.function.HandlerFunction;
import infra.web.handler.function.RequestPredicate;
import infra.web.handler.function.RequestPredicates;
import infra.web.handler.function.RouterFunctions;
import infra.web.handler.function.ServerResponse;

import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

class SupportedVersionVisitorTests {

  @Test
  @SuppressWarnings("removal")
  void collectsVersionsFromNestedAndCompositeRoutesOnly() {
    var strategy = mock(DefaultApiVersionStrategy.class);
    HandlerFunction<ServerResponse> handler = request -> ServerResponse.ok().build();
    RequestPredicate custom = request -> true;
    var filters = RequestPredicates.pathExtension("json")
            .and(RequestPredicates.accept(MediaType.APPLICATION_JSON))
            .and(RequestPredicates.param("detail", "true"))
            .and(custom.negate());
    var route = RouterFunctions.route()
            .nest(RequestPredicates.path("/api").and(RequestPredicates.version("1.0+")), builder -> builder
                    .GET("/items", filters.and(RequestPredicates.version("2.0").or(RequestPredicates.version("3.0+"))), handler)
                    .withAttribute("description", "items"))
            .resources(request -> Optional.empty())
            .add(request -> Optional.empty())
            .build();

    route.accept(new SupportedVersionVisitor(strategy));

    then(strategy).should().addMappedVersion("1.0");
    then(strategy).should().addMappedVersion("2.0");
    then(strategy).should().addMappedVersion("3.0");
    then(strategy).shouldHaveNoMoreInteractions();
  }

}
