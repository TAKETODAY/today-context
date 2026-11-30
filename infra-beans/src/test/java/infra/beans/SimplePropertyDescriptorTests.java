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

package infra.beans;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

import java.beans.IndexedPropertyDescriptor;
import java.beans.IntrospectionException;
import java.beans.PropertyDescriptor;
import java.beans.PropertyEditorSupport;
import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * @author Chris Beams
 * @see ExtendedBeanInfoTests
 */
public class SimplePropertyDescriptorTests {

  @Test
  void copiesDescriptorFlagsEditorAndCustomAttributes() throws Exception {
    PropertyDescriptor original = new PropertyDescriptor("name", null, null);
    original.setDisplayName("Name");
    original.setShortDescription("Service name");
    original.setExpert(true);
    original.setHidden(true);
    original.setPreferred(true);
    original.setBound(true);
    original.setConstrained(true);
    original.setPropertyEditorClass(PropertyEditorSupport.class);
    original.setValue("category", "service");

    var copy = new ExtendedBeanInfo.SimplePropertyDescriptor(original);

    assertThat(copy.getName()).isEqualTo("name");
    assertThat(copy.getDisplayName()).isEqualTo("Name");
    assertThat(copy.getShortDescription()).isEqualTo("Service name");
    assertThat(copy.isExpert() && copy.isHidden() && copy.isPreferred()).isTrue();
    assertThat(copy.isBound() && copy.isConstrained()).isTrue();
    assertThat(copy.getValue("category")).isEqualTo("service");
    assertThat(copy.getPropertyEditorClass()).isEqualTo(PropertyEditorSupport.class);
    assertThat(copy).isEqualTo(original);
    copy.setConstrained(false);
    assertThat(copy).isNotEqualTo(original);
  }

  @Test
  void choosesTheMoreSpecificAccessorTypeAndRejectsInvalidAccessors() throws Exception {
    Method read = accessor("read");
    assertThat(PropertyDescriptorUtils.findPropertyType(read, accessor("write", Integer.class))).isEqualTo(Integer.class);
    assertThat(PropertyDescriptorUtils.findPropertyType(read, accessor("write", Object.class))).isEqualTo(Number.class);
    assertInvalidAccessors(() -> PropertyDescriptorUtils.findPropertyType(read, accessor("write", String.class)),
            "Type mismatch between read and write methods");
    assertInvalidAccessors(() -> PropertyDescriptorUtils.findPropertyType(accessor("read", int.class), null),
            "Bad read method arg count");
    assertInvalidAccessors(() -> PropertyDescriptorUtils.findPropertyType(accessor("nothing"), null),
            "Read method returns void");
    assertInvalidAccessors(() -> PropertyDescriptorUtils.findPropertyType(null, accessor("nothing")),
            "Bad write method arg count");
  }

  @Test
  void validatesIndexedAccessorsAndTheirArrayComponentCompatibility() throws Exception {
    Method read = accessor("read", int.class);
    Method write = accessor("write", int.class, Integer.class);
    assertThat(PropertyDescriptorUtils.findIndexedPropertyType("value", Integer[].class, read, write)).isEqualTo(Integer.class);
    assertThat(PropertyDescriptorUtils.findIndexedPropertyType("value", Number[].class, read,
            accessor("write", int.class, Object.class))).isEqualTo(Number.class);
    assertInvalidAccessors(() -> PropertyDescriptorUtils.findIndexedPropertyType("value", Number[].class, read, write),
            "Type mismatch between indexed and non-indexed methods");
    assertInvalidAccessors(() -> PropertyDescriptorUtils.findIndexedPropertyType("value", null, read,
            accessor("write", int.class, String.class)), "Type mismatch between indexed read and write methods");
    assertInvalidAccessors(() -> PropertyDescriptorUtils.findIndexedPropertyType("value", null, accessor("read"), null),
            "Bad indexed read method arg count");
    assertInvalidAccessors(() -> PropertyDescriptorUtils.findIndexedPropertyType("value", null, accessor("read", String.class), null),
            "Non int index to indexed read method");
    assertInvalidAccessors(() -> PropertyDescriptorUtils.findIndexedPropertyType("value", null, accessor("nothing", int.class), null),
            "Indexed read method returns void");
    assertInvalidAccessors(() -> PropertyDescriptorUtils.findIndexedPropertyType("value", null, null, accessor("nothing")),
            "Bad indexed write method arg count");
    assertInvalidAccessors(() -> PropertyDescriptorUtils.findIndexedPropertyType("value", null, null,
            accessor("write", String.class, Integer.class)), "Non int index to indexed write method");
  }

  private static void assertInvalidAccessors(ThrowingCallable action, String message) {
    assertThatExceptionOfType(IntrospectionException.class).isThrownBy(action).withMessageContaining(message);
  }

  private static Method accessor(String name, Class<?>... arguments) throws NoSuchMethodException {
    return Accessors.class.getDeclaredMethod(name, arguments);
  }

  interface Accessors {
    Number read();

    Number read(int index);

    Number read(String index);

    void nothing();

    void nothing(int index);

    void write(Integer value);

    void write(Object value);

    void write(String value);

    void write(int index, Integer value);

    void write(int index, Object value);

    void write(int index, String value);

    void write(String index, Integer value);
  }

  @Test
  public void toStringOutput() throws IntrospectionException, SecurityException, NoSuchMethodException {
    {
      Object pd = new ExtendedBeanInfo.SimplePropertyDescriptor("foo", null, null);
      assertThat(pd.toString()).contains(
              "PropertyDescriptor[name=foo, propertyType=null, readMethod=null");
    }
    {
      class C {
        @SuppressWarnings("unused")
        public Object setFoo(String foo) { return null; }
      }
      Method m = C.class.getMethod("setFoo", String.class);
      Object pd = new ExtendedBeanInfo.SimplePropertyDescriptor("foo", null, m);
      assertThat(pd.toString()).contains(
              "PropertyDescriptor[name=foo",
              "propertyType=class java.lang.String",
              "readMethod=null, writeMethod=public java.lang.Object");
    }
    {
      Object pd = new ExtendedBeanInfo.SimpleIndexedPropertyDescriptor("foo", null, null, null, null);
      assertThat(pd.toString()).contains(
              "PropertyDescriptor[name=foo, propertyType=null, indexedPropertyType=null");
    }
    {
      class C {
        @SuppressWarnings("unused")
        public Object setFoo(int i, String foo) { return null; }
      }
      Method m = C.class.getMethod("setFoo", int.class, String.class);
      Object pd = new ExtendedBeanInfo.SimpleIndexedPropertyDescriptor("foo", null, null, null, m);
      assertThat(pd.toString()).contains(
              "PropertyDescriptor[name=foo, propertyType=null",
              "indexedPropertyType=class java.lang.String",
              "indexedWriteMethod=public java.lang.Object");
    }
  }

  @Test
  public void nonIndexedEquality() throws IntrospectionException, SecurityException, NoSuchMethodException {
    Object pd1 = new ExtendedBeanInfo.SimplePropertyDescriptor("foo", null, null);
    assertThat(pd1).isEqualTo(pd1);

    Object pd2 = new ExtendedBeanInfo.SimplePropertyDescriptor("foo", null, null);
    assertThat(pd1).isEqualTo(pd2);
    assertThat(pd2).isEqualTo(pd1);

    @SuppressWarnings("unused")
    class C {
      public Object setFoo(String foo) { return null; }

      public String getFoo() { return null; }
    }
    Method wm1 = C.class.getMethod("setFoo", String.class);
    Object pd3 = new ExtendedBeanInfo.SimplePropertyDescriptor("foo", null, wm1);
    assertThat(pd1).isNotEqualTo(pd3);
    assertThat(pd3).isNotEqualTo(pd1);

    Method rm1 = C.class.getMethod("getFoo");
    Object pd4 = new ExtendedBeanInfo.SimplePropertyDescriptor("foo", rm1, null);
    assertThat(pd1).isNotEqualTo(pd4);
    assertThat(pd4).isNotEqualTo(pd1);

    Object pd5 = new PropertyDescriptor("foo", null, null);
    assertThat(pd1).isEqualTo(pd5);
    assertThat(pd5).isEqualTo(pd1);

    Object pd6 = "not a PD";
    assertThat(pd1).isNotEqualTo(pd6);
    assertThat(pd6).isNotEqualTo(pd1);

    Object pd7 = null;
    assertThat(pd1).isNotEqualTo(pd7);
    assertThat(pd7).isNotEqualTo(pd1);
  }

  @Test
  public void indexedEquality() throws IntrospectionException, SecurityException, NoSuchMethodException {
    Object pd1 = new ExtendedBeanInfo.SimpleIndexedPropertyDescriptor("foo", null, null, null, null);
    assertThat(pd1).isEqualTo(pd1);

    Object pd2 = new ExtendedBeanInfo.SimpleIndexedPropertyDescriptor("foo", null, null, null, null);
    assertThat(pd1).isEqualTo(pd2);
    assertThat(pd2).isEqualTo(pd1);

    @SuppressWarnings("unused")
    class C {
      public Object setFoo(int i, String foo) { return null; }

      public String getFoo(int i) { return null; }
    }
    Method wm1 = C.class.getMethod("setFoo", int.class, String.class);
    Object pd3 = new ExtendedBeanInfo.SimpleIndexedPropertyDescriptor("foo", null, null, null, wm1);
    assertThat(pd1).isNotEqualTo(pd3);
    assertThat(pd3).isNotEqualTo(pd1);

    Method rm1 = C.class.getMethod("getFoo", int.class);
    Object pd4 = new ExtendedBeanInfo.SimpleIndexedPropertyDescriptor("foo", null, null, rm1, null);
    assertThat(pd1).isNotEqualTo(pd4);
    assertThat(pd4).isNotEqualTo(pd1);

    Object pd5 = new IndexedPropertyDescriptor("foo", null, null, null, null);
    assertThat(pd1).isEqualTo(pd5);
    assertThat(pd5).isEqualTo(pd1);

    Object pd6 = "not a PD";
    assertThat(pd1).isNotEqualTo(pd6);
    assertThat(pd6).isNotEqualTo(pd1);

    Object pd7 = null;
    assertThat(pd1).isNotEqualTo(pd7);
    assertThat(pd7).isNotEqualTo(pd1);
  }

}
