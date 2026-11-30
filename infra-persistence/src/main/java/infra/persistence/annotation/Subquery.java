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

package infra.persistence.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import infra.aot.hint.annotation.Reflective;
import infra.core.annotation.AliasFor;
import infra.lang.Constant;

/**
 * Generates a {@code targetColumn IN (SELECT select FROM junctionTable WHERE fieldColumn = ?)},
 * {@code targetColumn NOT IN (SELECT ...)}, or a scalar comparison such as
 * {@code targetColumn > (SELECT select FROM junctionTable WHERE fieldColumn = ?)} predicate.
 *
 * <p>Used on a field of an {@link EntityRef @EntityRef} query class. The generated
 * predicate targets the referenced entity's ID column by default:
 *
 * <pre>{@code
 * @EntityRef(Label.class)
 * class TagQuery {
 *   @Subquery(fromTable = "article_label", select = "label_id")
 *   public final Long articleId;
 * }
 * }</pre>
 *
 * <p>The junction table name can be specified directly via {@link #fromTable()}, or
 * resolved from an entity class via {@link #from()}:
 *
 * <pre>{@code
 * @EntityRef(Label.class)
 * class TagQuery {
 *   @Subquery(from = ArticleLabel.class, select = "label_id")
 *   public final Long articleId;
 * }
 * }</pre>
 *
 * <p>The {@code WHERE} column in the junction table is resolved automatically
 * from the annotated field's mapped column name.
 *
 * <p>Given {@code Label} has {@code @Id Long id} mapped to column {@code id},
 * this generates:
 * <pre>{@code
 * id IN (SELECT label_id FROM article_label WHERE article_id = ?)
 * }</pre>
 *
 * <p>Use {@link #target()} to match against a non-ID column of the referenced
 * entity:
 *
 * <pre>{@code
 * @EntityRef(Label.class)
 * class TagQuery {
 *   @Subquery(fromTable = "article_label", select = "label_id", target = "code")
 *   public final Long articleId;
 * }
 * // label.code IN (SELECT label_id FROM article_label WHERE article_id = ?)
 * }</pre>
 *
 * <p>Set {@link #negative()} to {@code true} to generate {@code NOT IN} instead.
 *
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
@Column
@Reflective
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Subquery {

  /**
   * Column selected in the subquery, matching the referenced entity's ID.
   *
   * @return the select column name
   */
  String select();

  /**
   * The junction (many-to-many) table name.
   *
   * <p>Ignored when {@link #from()} is set to a non-default value; the table
   * name is then resolved from that entity's {@link Table @Table} annotation.
   *
   * @return the junction table name
   */
  String fromTable() default "";

  /**
   * An entity class whose {@link Table @Table} provides the junction table name.
   *
   * <p>When set to a non-default value, the table name is resolved from this
   * entity's {@code @Table} annotation, and {@link #fromTable()} is ignored.
   *
   * @return the junction entity class
   */
  Class<?> from() default void.class;

  /**
   * Override the {@code WHERE} column in the junction table.
   *
   * <p>An alias for {@link Column#value()}. When blank (default), the annotated
   * field's mapped column name is used.
   *
   * @return the column name, or {@link Constant#BLANK} if not specified
   */
  @AliasFor(annotation = Column.class, attribute = "value")
  String where() default Constant.BLANK;

  /**
   * Operator between the junction table's {@link #where()} column and the bound value.
   *
   * <p>Defaults to {@code =}. For example, {@code whereOperator = ">="}
   * generates {@code WHERE fieldColumn >= ?}. This is independent of
   * {@link #operator()}, which compares the target column with the subquery result.
   *
   * @return the operator for the subquery's {@code WHERE} predicate
   */
  String whereOperator() default "=";

  /**
   * The target column of the referenced entity to match against.
   *
   * <p>When blank (default), the referenced entity's ID column is used. Otherwise
   * the value is first resolved as a property of the referenced entity — using
   * that property's mapped column, so a {@link Column @Column} rename is honoured —
   * and falls back to the raw column name when no such property exists.
   *
   * @return the target property or column name, or {@link Constant#BLANK} to use
   * the ID column
   */
  String target() default Constant.BLANK;

  /**
   * Whether to generate {@code NOT IN} instead of {@code IN}.
   *
   * @return {@code true} for {@code NOT IN (SELECT ...)}, {@code false} for
   * {@code IN (SELECT ...)}
   */
  boolean negative() default false;

  /**
   * Comparison operator to use between the target column and the subquery.
   *
   * <p>When not specified, {@code IN} or {@code NOT IN} is generated according to
   * {@link #negative()}. When specified, this operator is used instead and
   * {@link #negative()} is ignored.
   *
   * <p>For example, {@code operator = ">"} generates:
   * <pre>{@code
   * score > (SELECT MAX(score) FROM exam_result WHERE student_id = ?)
   * }</pre>
   *
   * @return the SQL comparison operator, or {@link Constant#DEFAULT_NONE} when
   * not specified
   */
  String operator() default Constant.DEFAULT_NONE;

}
