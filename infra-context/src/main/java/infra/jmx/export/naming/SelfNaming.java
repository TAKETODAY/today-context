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

package infra.jmx.export.naming;

import javax.management.MalformedObjectNameException;
import javax.management.ObjectName;

import infra.jmx.export.MBeanExporter;
import infra.jmx.support.ObjectNameManager;

/**
 * Interface that allows infrastructure components to provide their own
 * {@code ObjectName}s to the {@code MBeanExporter}.
 *
 * <p><b>Note:</b> This interface is mainly intended for internal usage.
 *
 * @author Rob Harrop
 * @see MBeanExporter
 * @since 1.0
 */
public interface SelfNaming {

  /**
   * Return the {@code ObjectName} for the implementing object.
   *
   * @throws MalformedObjectNameException if thrown by the ObjectName constructor
   * @see ObjectName#ObjectName(String)
   * @see ObjectName#getInstance(String)
   * @see ObjectNameManager#getInstance(String)
   */
  ObjectName getObjectName() throws MalformedObjectNameException;

}
