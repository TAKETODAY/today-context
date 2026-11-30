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

package infra.jdbc.parsing;

import org.junit.jupiter.api.Test;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;

import infra.jdbc.ParameterBinder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class QueryParameterTests {

  @Test
  void bindsOnlyAfterConfigurationAndUsesTheCurrentIndices() throws Exception {
    var statement = mock(PreparedStatement.class);
    var parameter = new QueryParameter("quantity", ParameterIndexHolder.valueOf(1));
    assertThat(parameter.getBinder()).isNull();

    parameter.setTo(statement);
    verifyNoInteractions(statement);

    var indices = ParameterIndexHolder.valueOf(List.of(2, 4));
    var binder = ParameterBinder.forInt(7);
    parameter.setHolder(indices);
    parameter.setSetter(binder);
    parameter.setTo(statement);

    assertThat(parameter.getName()).isEqualTo("quantity");
    assertThat(parameter.getHolder()).isSameAs(indices);
    assertThat(parameter.getBinder()).isSameAs(binder);
    then(statement).should().setInt(2, 7);
    then(statement).should().setInt(4, 7);
    then(statement).shouldHaveNoMoreInteractions();
  }

  @Test
  void propagatesAnErrorFromTheStatement() throws Exception {
    var statement = mock(PreparedStatement.class);
    var failure = new SQLException("binding failed");
    willThrow(failure).given(statement).setInt(1, 7);
    var parameter = new QueryParameter("quantity", ParameterIndexHolder.valueOf(1));
    parameter.setSetter(ParameterBinder.forInt(7));

    assertThatExceptionOfType(SQLException.class).isThrownBy(() -> parameter.setTo(statement)).isSameAs(failure);
  }

  @Test
  void distinguishesParametersByNameBinderAndIndices() {
    var indices = ParameterIndexHolder.valueOf(1);
    var binder = ParameterBinder.forInt(7);
    var parameter = new QueryParameter("quantity", indices);
    parameter.setSetter(binder);
    var equivalent = new QueryParameter("quantity", indices);
    equivalent.setSetter(binder);

    assertThat(parameter.equals(parameter)).isTrue();
    assertThat(parameter).isEqualTo(equivalent).hasSameHashCodeAs(equivalent);
    assertThat(parameter).isNotEqualTo("quantity").isNotEqualTo(new QueryParameter("price", indices))
            .isNotEqualTo(new QueryParameter("quantity", indices));
    equivalent.setHolder(ParameterIndexHolder.valueOf(2));
    assertThat(parameter).isNotEqualTo(equivalent);
    assertThat(parameter.toString()).contains("QueryParameter: 'quantity' setter:");
  }

}
