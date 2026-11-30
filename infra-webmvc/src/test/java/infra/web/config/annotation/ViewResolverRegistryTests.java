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

package infra.web.config.annotation;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import infra.beans.DirectFieldAccessor;
import infra.beans.factory.BeanInitializationException;
import infra.context.ConfigurableApplicationContext;
import infra.context.annotation.AnnotationConfigApplicationContext;
import infra.core.Ordered;
import infra.web.accept.ContentNegotiationManager;
import infra.web.view.BeanNameViewResolver;
import infra.web.view.ContentNegotiatingViewResolver;
import infra.web.view.ViewResolver;
import infra.web.view.freemarker.FreeMarkerConfigurer;
import infra.web.view.freemarker.FreeMarkerViewResolver;
import infra.web.view.groovy.GroovyMarkupConfigurer;
import infra.web.view.groovy.GroovyMarkupViewResolver;
import infra.web.view.json.JacksonJsonView;
import infra.web.view.script.ScriptTemplateConfigurer;
import infra.web.view.script.ScriptTemplateViewResolver;
import infra.web.view.xml.MarshallingView;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
class ViewResolverRegistryTests {

  private ViewResolverRegistry registry;

  @BeforeEach
  public void setup() {
    AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
    context.registerSingleton("freeMarkerConfigurer", FreeMarkerConfigurer.class);
    context.registerSingleton("groovyMarkupConfigurer", GroovyMarkupConfigurer.class);
    context.registerSingleton("scriptTemplateConfigurer", ScriptTemplateConfigurer.class);

    context.refresh();
    this.registry = new ViewResolverRegistry(new ContentNegotiationManager(), context);
  }

  @Test
  public void order() {
    assertThat(this.registry.getOrder()).isEqualTo(Ordered.LOWEST_PRECEDENCE);
    this.registry.enableContentNegotiation();
    assertThat(this.registry.getOrder()).isEqualTo(Ordered.HIGHEST_PRECEDENCE);
  }

  @Test
  public void hasRegistrations() {
    assertThat(this.registry.hasRegistrations()).isFalse();
    this.registry.freeMarker();
    assertThat(this.registry.hasRegistrations()).isTrue();
  }

  @Test
  public void hasRegistrationsWhenContentNegotiationEnabled() {
    assertThat(this.registry.hasRegistrations()).isFalse();
    this.registry.enableContentNegotiation();
    assertThat(this.registry.hasRegistrations()).isTrue();
  }

  @Test
  public void noResolvers() {
    assertThat(this.registry.getViewResolvers()).isNotNull();
    assertThat(this.registry.getViewResolvers()).isEmpty();
    assertThat(this.registry.hasRegistrations()).isFalse();
  }

  @Test
  public void beanName() {
    this.registry.beanName();
    assertThat(this.registry.getViewResolvers()).hasSize(1);
    assertThat(registry.getViewResolvers().get(0).getClass()).isEqualTo(BeanNameViewResolver.class);
  }

  @Test
  public void freeMarker() {
    this.registry.freeMarker().prefix("/").suffix(".fmt").cache(false);
    FreeMarkerViewResolver resolver = checkAndGetResolver(FreeMarkerViewResolver.class);
    checkPropertyValues(resolver, "prefix", "/", "suffix", ".fmt", "cacheLimit", 0);
  }

  @Test
  public void freeMarkerDefaultValues() {
    this.registry.freeMarker();
    FreeMarkerViewResolver resolver = checkAndGetResolver(FreeMarkerViewResolver.class);
    checkPropertyValues(resolver, "prefix", "", "suffix", ".ftl");
  }

  @Test
  public void groovyMarkup() {
    this.registry.groovy().prefix("/").suffix(".groovy").cache(true);
    GroovyMarkupViewResolver resolver = checkAndGetResolver(GroovyMarkupViewResolver.class);
    checkPropertyValues(resolver, "prefix", "/", "suffix", ".groovy", "cacheLimit", 1024);
  }

  @Test
  public void groovyMarkupDefaultValues() {
    this.registry.groovy();
    GroovyMarkupViewResolver resolver = checkAndGetResolver(GroovyMarkupViewResolver.class);
    checkPropertyValues(resolver, "prefix", "", "suffix", ".tpl");
  }

  @Test
  public void scriptTemplate() {
    this.registry.scriptTemplate().prefix("/").suffix(".html").cache(true);
    ScriptTemplateViewResolver resolver = checkAndGetResolver(ScriptTemplateViewResolver.class);
    checkPropertyValues(resolver, "prefix", "/", "suffix", ".html", "cacheLimit", 1024);
  }

  @Test
  public void scriptTemplateDefaultValues() {
    this.registry.scriptTemplate();
    ScriptTemplateViewResolver resolver = checkAndGetResolver(ScriptTemplateViewResolver.class);
    checkPropertyValues(resolver, "prefix", "", "suffix", "");
  }

  @Test
  public void contentNegotiation() {
    JacksonJsonView view = new JacksonJsonView();
    this.registry.enableContentNegotiation(view);
    ContentNegotiatingViewResolver resolver = checkAndGetResolver(ContentNegotiatingViewResolver.class);
    assertThat(resolver.getDefaultViews()).isEqualTo(Arrays.asList(view));
    assertThat(this.registry.getOrder()).isEqualTo(Ordered.HIGHEST_PRECEDENCE);
  }

  @Test
  public void contentNegotiationAddsDefaultViewRegistrations() {
    JacksonJsonView view1 = new JacksonJsonView();
    this.registry.enableContentNegotiation(view1);

    ContentNegotiatingViewResolver resolver1 = checkAndGetResolver(ContentNegotiatingViewResolver.class);
    assertThat(resolver1.getDefaultViews()).isEqualTo(Arrays.asList(view1));

    MarshallingView view2 = new MarshallingView();
    this.registry.enableContentNegotiation(view2);

    ContentNegotiatingViewResolver resolver2 = checkAndGetResolver(ContentNegotiatingViewResolver.class);
    assertThat(resolver2.getDefaultViews()).isEqualTo(Arrays.asList(view1, view2));
    assertThat(resolver2).isSameAs(resolver1);
  }

  @Test
  void constructorWithNullArguments() {
    ViewResolverRegistry registry = new ViewResolverRegistry(null, null);

    assertThat(registry.hasRegistrations()).isFalse();
    assertThat(registry.getOrder()).isEqualTo(Ordered.LOWEST_PRECEDENCE);
    assertThat(registry.getViewResolvers()).isEmpty();
  }

  @Test
  void enableContentNegotiationWithUseNotAcceptableStatus() {
    ViewResolverRegistry registry = new ViewResolverRegistry(null, null);
    JacksonJsonView view = new JacksonJsonView();

    registry.enableContentNegotiation(true, view);

    assertThat(registry.hasRegistrations()).isTrue();
    assertThat(registry.getOrder()).isEqualTo(Ordered.HIGHEST_PRECEDENCE);
    ContentNegotiatingViewResolver resolver = (ContentNegotiatingViewResolver) registry.getViewResolvers().get(0);
    assertThat(resolver.isUseNotAcceptableStatusCode()).isTrue();
  }

  @Test
  void enableContentNegotiationMultipleTimes() {
    ViewResolverRegistry registry = new ViewResolverRegistry(null, null);
    JacksonJsonView view1 = new JacksonJsonView();
    MarshallingView view2 = new MarshallingView();

    registry.enableContentNegotiation(view1);
    registry.enableContentNegotiation(view2);

    assertThat(registry.hasRegistrations()).isTrue();
    ContentNegotiatingViewResolver resolver = (ContentNegotiatingViewResolver) registry.getViewResolvers().get(0);
    assertThat(resolver.getDefaultViews()).containsExactly(view1, view2);
  }

  @Test
  void beanNameAddsBeanNameViewResolver() {
    ViewResolverRegistry registry = new ViewResolverRegistry(null, null);

    registry.beanName();

    assertThat(registry.hasRegistrations()).isTrue();
    assertThat(registry.getViewResolvers()).hasSize(1);
    assertThat(registry.getViewResolvers().get(0)).isInstanceOf(BeanNameViewResolver.class);
  }

  @Test
  void viewResolverAddsCustomViewResolver() {
    ViewResolverRegistry registry = new ViewResolverRegistry(null, null);
    ViewResolver customResolver = new BeanNameViewResolver();

    registry.viewResolver(customResolver);

    assertThat(registry.hasRegistrations()).isTrue();
    assertThat(registry.getViewResolvers()).containsExactly(customResolver);
  }

  @Test
  void viewResolverThrowsExceptionForContentNegotiatingViewResolver() {
    ViewResolverRegistry registry = new ViewResolverRegistry(null, null);
    ContentNegotiatingViewResolver cnvr = new ContentNegotiatingViewResolver();

    assertThatThrownBy(() -> registry.viewResolver(cnvr))
            .isInstanceOf(BeanInitializationException.class)
            .hasMessageContaining("addViewResolver cannot be used to configure a ContentNegotiatingViewResolver");
  }

  @Test
  void orderMethodSetsCustomOrder() {
    ViewResolverRegistry registry = new ViewResolverRegistry(null, null);
    int customOrder = 100;

    registry.order(customOrder);

    assertThat(registry.getOrder()).isEqualTo(customOrder);
  }

  @Test
  void orderReturnsLowestPrecedenceByDefault() {
    ViewResolverRegistry registry = new ViewResolverRegistry(null, null);

    assertThat(registry.getOrder()).isEqualTo(Ordered.LOWEST_PRECEDENCE);
  }

  @Test
  void getViewResolversReturnsContentNegotiatingResolverWhenPresent() {
    ViewResolverRegistry registry = new ViewResolverRegistry(null, null);
    JacksonJsonView view = new JacksonJsonView();

    registry.enableContentNegotiation(view);

    List<ViewResolver> resolvers = registry.getViewResolvers();
    assertThat(resolvers).hasSize(1);
    assertThat(resolvers.get(0)).isInstanceOf(ContentNegotiatingViewResolver.class);
  }

  @Test
  void getViewResolversReturnsRegularResolversWhenNoContentNegotiation() {
    ViewResolverRegistry registry = new ViewResolverRegistry(null, null);
    registry.beanName();

    List<ViewResolver> resolvers = registry.getViewResolvers();
    assertThat(resolvers).hasSize(1);
    assertThat(resolvers.get(0)).isInstanceOf(BeanNameViewResolver.class);
  }

  @Test
  void freeMarkerThrowsExceptionWhenConfigurerNotFound() {
    ConfigurableApplicationContext context = createApplicationContext();
    ViewResolverRegistry registry = new ViewResolverRegistry(new ContentNegotiationManager(), context);

    assertThatThrownBy(registry::freeMarker)
            .isInstanceOf(BeanInitializationException.class)
            .hasMessageContaining("In addition to a FreeMarker view resolver");
  }

  @Test
  void groovyThrowsExceptionWhenConfigurerNotFound() {
    ConfigurableApplicationContext context = createApplicationContext();
    ViewResolverRegistry registry = new ViewResolverRegistry(new ContentNegotiationManager(), context);

    assertThatThrownBy(registry::groovy)
            .isInstanceOf(BeanInitializationException.class)
            .hasMessageContaining("In addition to a Groovy markup view resolver");
  }

  @Test
  void scriptTemplateThrowsExceptionWhenConfigurerNotFound() {
    ConfigurableApplicationContext context = createApplicationContext();
    ViewResolverRegistry registry = new ViewResolverRegistry(new ContentNegotiationManager(), context);

    assertThatThrownBy(registry::scriptTemplate)
            .isInstanceOf(BeanInitializationException.class)
            .hasMessageContaining("In addition to a script template view resolver");
  }

  @Test
  void notFoundBeanOfTypeReturnsTrueWhenNoBeans() {
    ConfigurableApplicationContext context = createApplicationContext();
    ViewResolverRegistry registry = new ViewResolverRegistry(new ContentNegotiationManager(), context);

    boolean result = registry.notFoundBeanOfType(FreeMarkerConfigurer.class);

    assertThat(result).isTrue();
  }

  private ConfigurableApplicationContext createApplicationContext() {
    ConfigurableApplicationContext context = new AnnotationConfigApplicationContext();
    context.refresh();
    return context;
  }

  @Test
  void notFoundBeanOfTypeReturnsFalseWhenBeansExist() {
    AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
    context.registerSingleton("freeMarkerConfigurer", FreeMarkerConfigurer.class);
    ViewResolverRegistry registry = new ViewResolverRegistry(new ContentNegotiationManager(), context);
    context.refresh();
    boolean result = registry.notFoundBeanOfType(FreeMarkerConfigurer.class);

    assertThat(result).isFalse();
  }

  @SuppressWarnings("unchecked")
  private <T extends ViewResolver> T checkAndGetResolver(Class<T> resolverType) {
    assertThat(this.registry.getViewResolvers()).isNotNull();
    assertThat(this.registry.getViewResolvers()).hasSize(1);
    assertThat(this.registry.getViewResolvers().get(0).getClass()).isEqualTo(resolverType);
    return (T) registry.getViewResolvers().get(0);
  }

  private void checkPropertyValues(ViewResolver resolver, Object... nameValuePairs) {
    DirectFieldAccessor accessor = new DirectFieldAccessor(resolver);
    for (int i = 0; i < nameValuePairs.length; i++, i++) {
      Object expected = nameValuePairs[i + 1];
      Object actual = accessor.getPropertyValue((String) nameValuePairs[i]);
      assertThat(actual).isEqualTo(expected);
    }
  }

}
