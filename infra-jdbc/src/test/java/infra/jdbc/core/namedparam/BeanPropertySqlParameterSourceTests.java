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

package infra.jdbc.core.namedparam;

import org.junit.jupiter.api.Test;

import java.sql.Types;
import java.util.Arrays;

import infra.beans.testfixture.beans.TestBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * @author Rick Evans
 * @author Juergen Hoeller
 * @author Arjen Poutsma
 * @author Juergen Hoeller
 */
public class BeanPropertySqlParameterSourceTests {

  @Test
  void simpleParameterSourceResolvesGettersAndFieldsAndHonorsTypeOverrides() {
    var source = new SimplePropertySqlParameterSource(new MixedParameters());

    assertThat(source.hasValue("label")).isTrue();
    assertThat(source.getValue("label")).isEqualTo("from getter");
    assertThat(source.getSqlType("label")).isEqualTo(Types.VARCHAR);
    assertThat(source.getValue("count")).isEqualTo(4);
    assertThat(source.getSqlType("count")).isEqualTo(Types.INTEGER);
    source.registerSqlType("count", Types.NUMERIC);
    assertThat(source.getSqlType("count")).isEqualTo(Types.NUMERIC);

    assertThat(source.hasValue("missing")).isFalse();
    assertThat(source.getSqlType("missing")).isEqualTo(SqlParameterSource.TYPE_UNKNOWN);
    assertThatIllegalArgumentException().isThrownBy(() -> source.getValue("missing"))
            .withMessageContaining("missing");
  }

  private static final class MixedParameters {

    private final int count = 4;

    public String getLabel() {
      return "from getter";
    }
  }

  @Test
  public void withNullBeanPassedToCtor() {
    assertThatIllegalArgumentException().isThrownBy(() ->
            new BeanPropertySqlParameterSource(null));
  }

  @Test
  public void getValueWhereTheUnderlyingBeanHasNoSuchProperty() {
    BeanPropertySqlParameterSource source = new BeanPropertySqlParameterSource(new TestBean());
    assertThatIllegalArgumentException()
            .isThrownBy(() -> source.getValue("thisPropertyDoesNotExist"));
  }

  @Test
  public void successfulPropertyAccess() {
    BeanPropertySqlParameterSource source = new BeanPropertySqlParameterSource(new TestBean("tb", 99));
    assertThat(Arrays.asList(source.getReadablePropertyNames()).contains("name")).isTrue();
    assertThat(Arrays.asList(source.getReadablePropertyNames()).contains("age")).isTrue();
    assertThat(source.getValue("name")).isEqualTo("tb");
    assertThat(source.getValue("age")).isEqualTo(99);
    assertThat(source.getSqlType("name")).isEqualTo(Types.VARCHAR);
    assertThat(source.getSqlType("age")).isEqualTo(Types.INTEGER);
  }

  @Test
  public void successfulPropertyAccessWithOverriddenSqlType() {
    BeanPropertySqlParameterSource source = new BeanPropertySqlParameterSource(new TestBean("tb", 99));
    source.registerSqlType("age", Types.NUMERIC);
    assertThat(source.getValue("name")).isEqualTo("tb");
    assertThat(source.getValue("age")).isEqualTo(99);
    assertThat(source.getSqlType("name")).isEqualTo(Types.VARCHAR);
    assertThat(source.getSqlType("age")).isEqualTo(Types.NUMERIC);
  }

  @Test
  public void hasValueWhereTheUnderlyingBeanHasNoSuchProperty() {
    BeanPropertySqlParameterSource source = new BeanPropertySqlParameterSource(new TestBean());
    assertThat(source.hasValue("thisPropertyDoesNotExist")).isFalse();
  }

  @Test
  public void getValueWhereTheUnderlyingBeanPropertyIsNotReadable() {
    BeanPropertySqlParameterSource source = new BeanPropertySqlParameterSource(new NoReadableProperties());
    assertThatIllegalArgumentException()
            .isThrownBy(() -> source.getValue("noOp"));
  }

  @Test
  public void hasValueWhereTheUnderlyingBeanPropertyIsNotReadable() {
    BeanPropertySqlParameterSource source = new BeanPropertySqlParameterSource(new NoReadableProperties());
    assertThat(source.hasValue("noOp")).isFalse();
  }

  @Test
  public void toStringShowsParameterDetails() {
    BeanPropertySqlParameterSource source = new BeanPropertySqlParameterSource(new TestBean("tb", 99));
    assertThat(source.toString())
            .startsWith("BeanPropertySqlParameterSource {")
            .contains("name=tb (type:VARCHAR)")
            .contains("age=99 (type:INTEGER)")
            .endsWith("}");
  }

  @Test
  public void toStringShowsCustomSqlType() {
    BeanPropertySqlParameterSource source = new BeanPropertySqlParameterSource(new TestBean("tb", 99));
    source.registerSqlType("name", Integer.MAX_VALUE);
    assertThat(source.toString())
            .startsWith("BeanPropertySqlParameterSource {")
            .contains("name=tb (type:" + Integer.MAX_VALUE + ")")
            .contains("age=99 (type:INTEGER)")
            .endsWith("}");
  }

  @Test
  public void toStringDoesNotShowTypeUnknown() {
    BeanPropertySqlParameterSource source = new BeanPropertySqlParameterSource(new TestBean("tb", 99));
    assertThat(source.toString())
            .startsWith("BeanPropertySqlParameterSource {")
            .contains("beanFactory=null")
            .doesNotContain("beanFactory=null (type:")
            .endsWith("}");
  }

  @SuppressWarnings("unused")
  private static final class NoReadableProperties {

    public void setNoOp(String noOp) {
    }
  }

}
