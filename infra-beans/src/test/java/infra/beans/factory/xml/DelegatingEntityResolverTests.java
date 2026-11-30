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

package infra.beans.factory.xml;

import org.junit.jupiter.api.Test;
import org.xml.sax.EntityResolver;
import org.xml.sax.InputSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for the {@link DelegatingEntityResolver} class.
 *
 * @author Rick Evans
 * @author Chris Beams
 */
public class DelegatingEntityResolverTests {

  @Test
  void delegatesKnownSuffixesAndLeavesOtherEntitiesToTheParser() throws Exception {
    var dtd = mock(EntityResolver.class, "dtd");
    var schema = mock(EntityResolver.class, "schema");
    var dtdSource = new InputSource();
    var schemaSource = new InputSource();
    given(dtd.resolveEntity("public", "beans.dtd")).willReturn(dtdSource);
    given(schema.resolveEntity("public", "beans.xsd")).willReturn(schemaSource);

    var resolver = new DelegatingEntityResolver(dtd, schema);
    assertThat(resolver.resolveEntity("public", "beans.dtd")).isSameAs(dtdSource);
    assertThat(resolver.resolveEntity("public", "beans.xsd")).isSameAs(schemaSource);
    assertThat(resolver.resolveEntity("public", "beans.xml")).isNull();
    assertThat(resolver.resolveEntity("public", null)).isNull();
    then(dtd).should().resolveEntity("public", "beans.dtd");
    then(schema).should().resolveEntity("public", "beans.xsd");
    assertThat(resolver.toString()).contains(".xsd to schema", ".dtd to dtd");
  }

  @Test
  public void testCtorWhereDtdEntityResolverIsNull() throws Exception {
    assertThatIllegalArgumentException().isThrownBy(() ->
            new DelegatingEntityResolver(null, new NoOpEntityResolver()));
  }

  @Test
  public void testCtorWhereSchemaEntityResolverIsNull() throws Exception {
    assertThatIllegalArgumentException().isThrownBy(() ->
            new DelegatingEntityResolver(new NoOpEntityResolver(), null));
  }

  @Test
  public void testCtorWhereEntityResolversAreBothNull() throws Exception {
    assertThatIllegalArgumentException().isThrownBy(() ->
            new DelegatingEntityResolver(null, null));
  }

  private static final class NoOpEntityResolver implements EntityResolver {
    @Override
    public InputSource resolveEntity(String publicId, String systemId) {
      return null;
    }
  }

}
