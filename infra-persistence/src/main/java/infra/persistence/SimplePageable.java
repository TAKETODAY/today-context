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

package infra.persistence;

import infra.core.style.ToStringBuilder;

/**
 * Simple Pageable
 *
 * @param pageNumber the current page
 * @param pageSize the number of items of that page
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
record SimplePageable(int pageNumber, int pageSize) implements Pageable {

  @Override
  public String toString() {
    return ToStringBuilder.forInstance(this)
            .append("pageNumber", pageNumber)
            .append("pageSize", pageSize)
            .toString();
  }

}
