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

package infra.aop.target;

import java.io.Serial;

import infra.beans.factory.BeanFactory;

/**
 * Simple {@link infra.aop.TargetSource} implementation,
 * freshly obtaining the specified target bean from its containing
 * {@link BeanFactory}.
 *
 * <p>Can obtain any kind of target bean: singleton, scoped, or prototype.
 * Typically, used for scoped beans.
 *
 * @author Juergen Hoeller
 * @author TODAY 2021/2/1 21:27
 * @since 1.0
 */
public class SimpleBeanTargetSource extends AbstractBeanFactoryTargetSource {
  @Serial
  private static final long serialVersionUID = 1L;

  @SuppressWarnings("NullAway")
  @Override
  public Object getTarget() {
    return getBeanFactory().getBean(getTargetBeanName());
  }

}
