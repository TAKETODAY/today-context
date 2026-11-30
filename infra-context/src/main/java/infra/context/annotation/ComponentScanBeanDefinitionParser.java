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

package infra.context.annotation;

import org.jspecify.annotations.Nullable;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import java.util.function.Consumer;
import java.util.regex.Pattern;

import infra.beans.BeanUtils;
import infra.beans.factory.config.BeanDefinition;
import infra.beans.factory.config.BeanDefinitionHolder;
import infra.beans.factory.parsing.BeanComponentDefinition;
import infra.beans.factory.parsing.CompositeComponentDefinition;
import infra.beans.factory.support.BeanNameGenerator;
import infra.beans.factory.xml.BeanDefinitionParser;
import infra.beans.factory.xml.ParserContext;
import infra.beans.factory.xml.XmlReaderContext;
import infra.context.ConfigurableApplicationContext;
import infra.core.type.filter.AnnotationTypeFilter;
import infra.core.type.filter.AspectJTypeFilter;
import infra.core.type.filter.AssignableTypeFilter;
import infra.core.type.filter.RegexPatternTypeFilter;
import infra.core.type.filter.TypeFilter;
import infra.util.ClassUtils;
import infra.util.ReflectionUtils;
import infra.util.StringUtils;

/**
 * Parser for the {@code <context:component-scan/>} element.
 *
 * @author Mark Fisher
 * @author Ramnivas Laddad
 * @author Juergen Hoeller
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
@SuppressWarnings("NullAway")
public class ComponentScanBeanDefinitionParser implements BeanDefinitionParser {

  private static final String BASE_PACKAGE_ATTRIBUTE = "base-package";

  private static final String RESOURCE_PATTERN_ATTRIBUTE = "resource-pattern";

  private static final String USE_DEFAULT_FILTERS_ATTRIBUTE = "use-default-filters";

  private static final String ANNOTATION_CONFIG_ATTRIBUTE = "annotation-config";

  private static final String NAME_GENERATOR_ATTRIBUTE = "name-generator";

  private static final String SCOPE_RESOLVER_ATTRIBUTE = "scope-resolver";

  private static final String SCOPED_PROXY_ATTRIBUTE = "scoped-proxy";

  private static final String EXCLUDE_FILTER_ELEMENT = "exclude-filter";

  private static final String INCLUDE_FILTER_ELEMENT = "include-filter";

  private static final String FILTER_TYPE_ATTRIBUTE = "type";

  private static final String FILTER_EXPRESSION_ATTRIBUTE = "expression";

  @Override
  @Nullable
  public BeanDefinition parse(Element element, ParserContext parserContext) {
    String basePackage = element.getAttribute(BASE_PACKAGE_ATTRIBUTE);
    basePackage = parserContext.getReaderContext().getEnvironment().resolvePlaceholders(basePackage);
    String[] basePackages = StringUtils.tokenizeToStringArray(basePackage,
            ConfigurableApplicationContext.CONFIG_LOCATION_DELIMITERS);

    // Actually scan for bean definitions and register them.
    ClassPathBeanDefinitionScanner scanner = configureScanner(parserContext, element);
    registerComponents(parserContext.getReaderContext(), scanner, basePackages, element);

    return null;
  }

  protected ClassPathBeanDefinitionScanner configureScanner(ParserContext parserContext, Element element) {
    boolean useDefaultFilters = true;
    if (element.hasAttribute(USE_DEFAULT_FILTERS_ATTRIBUTE)) {
      useDefaultFilters = Boolean.parseBoolean(element.getAttribute(USE_DEFAULT_FILTERS_ATTRIBUTE));
    }

    // Delegate bean definition registration to scanner class.
    ClassPathBeanDefinitionScanner scanner = createScanner(parserContext.getReaderContext(), useDefaultFilters);
    scanner.setBeanDefinitionDefaults(parserContext.getDelegate().getBeanDefinitionDefaults());
    scanner.setAutowireCandidatePatterns(parserContext.getDelegate().getAutowireCandidatePatterns());

    if (element.hasAttribute(RESOURCE_PATTERN_ATTRIBUTE)) {
      scanner.setResourcePattern(element.getAttribute(RESOURCE_PATTERN_ATTRIBUTE));
    }

    try {
      parseBeanNameGenerator(element, scanner);
    }
    catch (Exception ex) {
      parserContext.getReaderContext().error(ex.getMessage(), parserContext.extractSource(element), ex.getCause());
    }

    try {
      parseScope(element, scanner);
    }
    catch (Exception ex) {
      parserContext.getReaderContext().error(ex.getMessage(), parserContext.extractSource(element), ex.getCause());
    }

    parseTypeFilters(element, scanner, parserContext);

    return scanner;
  }

  protected ClassPathBeanDefinitionScanner createScanner(XmlReaderContext readerContext, boolean useDefaultFilters) {
    return new ClassPathBeanDefinitionScanner(readerContext.getRegistry(), useDefaultFilters,
            readerContext.getEnvironment(), readerContext.getResourceLoader());
  }

  protected void registerComponents(
          XmlReaderContext readerContext, ClassPathBeanDefinitionScanner scanner, String[] basePackages, Element element) {

    Object source = readerContext.extractSource(element);
    CompositeComponentDefinition compositeDef = new CompositeComponentDefinition(element.getTagName(), source);

    scanner.scan(new Consumer<BeanDefinitionHolder>() {
      @Override
      public void accept(BeanDefinitionHolder holder) {
        compositeDef.addNestedComponent(new BeanComponentDefinition(holder));
      }
    }, basePackages);

    // Register annotation config processors, if necessary.
    boolean annotationConfig = true;
    if (element.hasAttribute(ANNOTATION_CONFIG_ATTRIBUTE)) {
      annotationConfig = Boolean.parseBoolean(element.getAttribute(ANNOTATION_CONFIG_ATTRIBUTE));
    }
    if (annotationConfig) {
      AnnotationConfigUtils.registerAnnotationConfigProcessors(readerContext.getRegistry(), definition -> {
        definition.setSource(source);
        compositeDef.addNestedComponent(new BeanComponentDefinition(definition));
      });
    }

    readerContext.fireComponentRegistered(compositeDef);
  }

  protected void parseBeanNameGenerator(Element element, ClassPathBeanDefinitionScanner scanner) {
    if (element.hasAttribute(NAME_GENERATOR_ATTRIBUTE)) {
      BeanNameGenerator beanNameGenerator = instantiateUserDefinedStrategy(
              element.getAttribute(NAME_GENERATOR_ATTRIBUTE), BeanNameGenerator.class,
              scanner.getResourceLoader().getClassLoader());
      scanner.setBeanNameGenerator(beanNameGenerator);
    }
  }

  protected void parseScope(Element element, ClassPathBeanDefinitionScanner scanner) {
    // Register ScopeMetadataResolver if class name provided.
    if (element.hasAttribute(SCOPE_RESOLVER_ATTRIBUTE)) {
      if (element.hasAttribute(SCOPED_PROXY_ATTRIBUTE)) {
        throw new IllegalArgumentException(
                "Cannot define both 'scope-resolver' and 'scoped-proxy' on <component-scan> tag");
      }
      ScopeMetadataResolver scopeMetadataResolver = instantiateUserDefinedStrategy(
              element.getAttribute(SCOPE_RESOLVER_ATTRIBUTE), ScopeMetadataResolver.class,
              scanner.getResourceLoader().getClassLoader());
      scanner.setScopeMetadataResolver(scopeMetadataResolver);
    }

    if (element.hasAttribute(SCOPED_PROXY_ATTRIBUTE)) {
      String mode = element.getAttribute(SCOPED_PROXY_ATTRIBUTE);
      switch (mode) {
        case "no" -> scanner.setScopedProxyMode(ScopedProxyMode.NO);
        case "interfaces" -> scanner.setScopedProxyMode(ScopedProxyMode.INTERFACES);
        case "targetClass" -> scanner.setScopedProxyMode(ScopedProxyMode.TARGET_CLASS);
        default -> throw new IllegalArgumentException("scoped-proxy only supports 'no', 'interfaces' and 'targetClass'");
      }
    }
  }

  protected void parseTypeFilters(Element element, ClassPathBeanDefinitionScanner scanner, ParserContext parserContext) {
    // Parse exclude and include filter elements.
    ClassLoader classLoader = scanner.getResourceLoader().getClassLoader();
    NodeList nodeList = element.getChildNodes();
    int length = nodeList.getLength();
    for (int i = 0; i < length; i++) {
      Node node = nodeList.item(i);
      if (node.getNodeType() == Node.ELEMENT_NODE) {
        String localName = parserContext.getDelegate().getLocalName(node);
        try {
          if (INCLUDE_FILTER_ELEMENT.equals(localName)) {
            TypeFilter typeFilter = createTypeFilter((Element) node, classLoader, parserContext);
            scanner.addIncludeFilter(typeFilter);
          }
          else if (EXCLUDE_FILTER_ELEMENT.equals(localName)) {
            TypeFilter typeFilter = createTypeFilter((Element) node, classLoader, parserContext);
            scanner.addExcludeFilter(typeFilter);
          }
        }
        catch (ClassNotFoundException ex) {
          parserContext.getReaderContext().warning(
                  "Ignoring non-present type filter class: " + ex, parserContext.extractSource(element));
        }
        catch (Exception ex) {
          parserContext.getReaderContext().error(
                  ex.getMessage(), parserContext.extractSource(element), ex.getCause());
        }
      }
    }
  }

  protected TypeFilter createTypeFilter(Element element, @Nullable ClassLoader classLoader,
          ParserContext parserContext) throws ClassNotFoundException {

    String filterType = element.getAttribute(FILTER_TYPE_ATTRIBUTE);
    String expression = element.getAttribute(FILTER_EXPRESSION_ATTRIBUTE);
    expression = parserContext.getReaderContext().getEnvironment().resolvePlaceholders(expression);
    switch (filterType) {
      case "annotation":
        return new AnnotationTypeFilter(ClassUtils.forName(expression, classLoader));
      case "assignable":
        return new AssignableTypeFilter(ClassUtils.forName(expression, classLoader));
      case "aspectj":
        return new AspectJTypeFilter(expression, classLoader);
      case "regex":
        return new RegexPatternTypeFilter(Pattern.compile(expression));
      case "custom":
        Class<?> filterClass = ClassUtils.forName(expression, classLoader);
        if (!TypeFilter.class.isAssignableFrom(filterClass)) {
          throw new IllegalArgumentException(
                  "Class is not assignable to [%s]: %s".formatted(TypeFilter.class.getName(), expression));
        }
        return (TypeFilter) BeanUtils.newInstance(filterClass);
      default:
        throw new IllegalArgumentException("Unsupported filter type: " + filterType);
    }
  }

  private <T> T instantiateUserDefinedStrategy(
          String className, Class<T> strategyType, @Nullable ClassLoader classLoader) {

    T result;
    try {
      result = ReflectionUtils.accessibleConstructor(ClassUtils.<T>forName(className, classLoader)).newInstance();
    }
    catch (ClassNotFoundException ex) {
      throw new IllegalArgumentException("Class [%s] for strategy [%s] not found".formatted(className, strategyType.getName()), ex);
    }
    catch (Throwable ex) {
      throw new IllegalArgumentException("Unable to instantiate class [%s] for strategy [%s]: a zero-argument constructor is required"
              .formatted(className, strategyType.getName()), ex);
    }

    if (!strategyType.isInstance(result)) {
      throw new IllegalArgumentException("Provided class name must be an implementation of " + strategyType);
    }
    return result;
  }

}
