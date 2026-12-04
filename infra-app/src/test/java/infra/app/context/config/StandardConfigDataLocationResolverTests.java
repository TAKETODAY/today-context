/*
 * Copyright 2012-present the original author or authors.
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

package infra.app.context.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;

import infra.app.env.PropertiesPropertySourceLoader;
import infra.context.properties.bind.Binder;
import infra.core.env.PropertySource;
import infra.core.io.ClassPathResource;
import infra.core.io.DefaultResourceLoader;
import infra.core.io.ResourceLoader;
import infra.test.mock.env.MockEnvironment;
import infra.test.classpath.resources.ResourcePath;
import infra.test.classpath.resources.ResourcesRoot;
import infra.test.classpath.resources.WithResource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

/**
 * Tests for {@link StandardConfigDataLocationResolver}.
 *
 * @author Madhura Bhave
 * @author Phillip Webb
 * @author Moritz Halbritter
 * @author Sijun Yang
 */
class StandardConfigDataLocationResolverTests {

  private StandardConfigDataLocationResolver resolver;

  private final ConfigDataLocationResolverContext context = mock(ConfigDataLocationResolverContext.class);

  private MockEnvironment environment;

  private Binder environmentBinder;

  private final ResourceLoader resourceLoader = new DefaultResourceLoader();

  @BeforeEach
  void setup() {
    this.environment = new MockEnvironment();
    this.environmentBinder = Binder.get(this.environment);
    this.resolver = new StandardConfigDataLocationResolver(this.environmentBinder, this.resourceLoader);
  }

  @Test
  void isResolvableAlwaysReturnsTrue() {
    assertThat(this.resolver.isResolvable(this.context, ConfigDataLocation.valueOf("test"))).isTrue();
  }

  @Test
  @WithResource(name = "configdata/application.properties")
  void resolveWhenLocationIsDirectoryResolvesAllMatchingFilesInDirectory() {
    ConfigDataLocation location = ConfigDataLocation.valueOf("classpath:/configdata/");
    List<StandardConfigDataResource> locations = this.resolver.resolve(this.context, location);
    assertThat(locations).hasSize(1);
    assertThat(locations).extracting(Object::toString)
            .containsExactly("class path resource [configdata/application.properties]");
  }

  @Test
  @WithResource(name = "application.properties", content = "foo=bar")
  void resolveWhenLocationIsFileResolvesFile(@ResourcePath("application.properties") Path resource) {
    ConfigDataLocation location = ConfigDataLocation.valueOf("file:" + resource);
    List<StandardConfigDataResource> locations = this.resolver.resolve(this.context, location);
    assertThat(locations).hasSize(1);
    assertThat(locations).extracting(Object::toString)
            .containsExactly(filePath(resource));
  }

  @Test
  void resolveWhenLocationIsFileAndNoMatchingLoaderThrowsException() {
    ConfigDataLocation location = ConfigDataLocation
            .valueOf("file:src/test/resources/configdata/properties/application.unknown");
    assertThatIllegalStateException().isThrownBy(() -> this.resolver.resolve(this.context, location))
            .withMessageStartingWith("Unable to load config data from")
            .satisfies((ex) -> assertThat(ex.getCause()).hasMessageStartingWith("File extension is not known"));
  }

  @Test
  void resolveWhenLocationHasUnknownPrefixAndNoMatchingLoaderThrowsException() {
    ConfigDataLocation location = ConfigDataLocation.valueOf("typo:src/test/resources/configdata/properties/application.unknown");
    assertThatIllegalStateException().isThrownBy(() -> this.resolver.resolve(this.context, location))
            .withMessageStartingWith("Unable to load config data from")
            .satisfies((ex) -> assertThat(ex.getCause()).hasMessageStartingWith(
                    "Incorrect ConfigDataLocationResolver chosen or file extension is not known to any PropertySourceLoader"));
  }

  @Test
  void resolveWhenLocationWildcardIsSpecifiedForClasspathLocationThrowsException() {
    ConfigDataLocation location = ConfigDataLocation.valueOf("classpath*:application.properties");
    assertThatIllegalStateException().isThrownBy(() -> this.resolver.resolve(this.context, location))
            .withMessageContaining("Location 'classpath*:application.properties' cannot use classpath wildcards");
  }

  @Test
  void resolveWhenLocationWildcardIsNotBeforeLastSlashThrowsException() {
    ConfigDataLocation location = ConfigDataLocation.valueOf("file:src/test/resources/*/config/");
    assertThatIllegalStateException().isThrownBy(() -> this.resolver.resolve(this.context, location))
            .withMessageStartingWith("Location '")
            .withMessageEndingWith("' must end with '*/'");
  }

  @Test
  void createWhenConfigNameHasWildcardThrowsException() {
    this.environment.setProperty("app.config.name", "*/application");
    assertThatIllegalStateException()
            .isThrownBy(() -> new StandardConfigDataLocationResolver(this.environmentBinder,
                    this.resourceLoader))
            .withMessageStartingWith("Config name '")
            .withMessageEndingWith("' cannot contain '*'");
  }

  @Test
  void resolveWhenLocationHasMultipleWildcardsThrowsException() {
    ConfigDataLocation location = ConfigDataLocation.valueOf("file:src/test/resources/config/**/");
    assertThatIllegalStateException().isThrownBy(() -> this.resolver.resolve(this.context, location))
            .withMessageStartingWith("Location '")
            .withMessageEndingWith("' cannot contain multiple wildcards");
  }

  @Test
  @WithResource(name = "config/0-empty/testproperties.properties")
  @WithResource(name = "config/1-first/testproperties.properties", content = "first.property=apple")
  @WithResource(name = "config/2-second/testproperties.properties", content = "second.property=ball")
  @WithResource(name = "config/nested/3-third/testproperties.properties", content = "third.property=shouldnotbefound")
  void resolveWhenLocationIsWildcardDirectoriesRestrictsToOneLevelDeep(@ResourcesRoot Path resourcesRoot) {
    ConfigDataLocation location = ConfigDataLocation.valueOf("file:" + resourcesRoot + "/config/*/");
    this.environment.setProperty("app.config.name", "testproperties");
    this.resolver = new StandardConfigDataLocationResolver(this.environmentBinder, this.resourceLoader);
    List<StandardConfigDataResource> locations = this.resolver.resolve(this.context, location);
    assertThat(locations).hasSize(3);
    assertThat(locations).extracting(Object::toString)
            .contains(filePath(resourcesRoot.resolve("config/1-first/testproperties.properties")))
            .contains(filePath(resourcesRoot.resolve("config/2-second/testproperties.properties")))
            .doesNotContain(filePath(resourcesRoot.resolve("config/nested/3-third/testproperties.properties")));
  }

  @Test
  @WithResource(name = "config/0-empty/testproperties.properties")
  @WithResource(name = "config/1-first/testproperties.properties", content = "first.property=apple")
  @WithResource(name = "config/2-second/testproperties.properties", content = "second.property=ball")
  @WithResource(name = "config/nested/3-third/testproperties.properties", content = "third.property=shouldnotbefound")
  void resolveWhenLocationIsWildcardDirectoriesSortsAlphabeticallyBasedOnFixedPath(@ResourcesRoot Path resourcesRoot) {
    ConfigDataLocation location = ConfigDataLocation.valueOf("file:" + resourcesRoot + "/config/*/");
    this.environment.setProperty("app.config.name", "testproperties");
    this.resolver = new StandardConfigDataLocationResolver(this.environmentBinder, this.resourceLoader);
    List<StandardConfigDataResource> locations = this.resolver.resolve(this.context, location);
    assertThat(locations).extracting(Object::toString)
            .containsExactly(filePath(resourcesRoot.resolve("config/0-empty/testproperties.properties")),
                    filePath(resourcesRoot.resolve("config/1-first/testproperties.properties")),
                    filePath(resourcesRoot.resolve("config/2-second/testproperties.properties")));
  }

  @Test
  @WithResource(name = "a-file")
  void resolveWhenLocationIsWildcardAndMatchingFilePresentShouldNotFail(@ResourcePath("a-file") Path resource) {
    ConfigDataLocation location = ConfigDataLocation.valueOf("optional:file:" + resource + "/*/");
    assertThatNoException().isThrownBy(() -> this.resolver.resolve(this.context, location));
  }

  @Test
  @WithResource(name = "config/0-empty/testproperties.properties")
  @WithResource(name = "config/1-first/testproperties.properties", content = "first.property=apple")
  @WithResource(name = "config/2-second/testproperties.properties", content = "second.property=ball")
  @WithResource(name = "config/nested/3-third/testproperties.properties", content = "third.property=shouldnotbefound")
  void resolveWhenLocationIsWildcardFilesLoadsAllFilesThatMatch(@ResourcesRoot Path resourcesRoot) {
    ConfigDataLocation location = ConfigDataLocation
            .valueOf("file:" + resourcesRoot + "/config/*/testproperties.properties");
    List<StandardConfigDataResource> locations = this.resolver.resolve(this.context, location);
    assertThat(locations).hasSize(3);
    assertThat(locations).extracting(Object::toString)
            .contains(filePath(resourcesRoot.resolve("config/1-first/testproperties.properties")))
            .contains(filePath(resourcesRoot.resolve("config/2-second/testproperties.properties")))
            .doesNotContain(filePath(resourcesRoot.resolve("config/nested/3-third/testproperties.properties")));
  }

  @Test
  @WithResource(name = "configdata/properties/application.properties", content = "foo=bar")
  @WithResource(name = "configdata/properties/other.properties")
  void resolveWhenLocationIsRelativeAndFileResolves() {
    this.environment.setProperty("app.config.name", "other");
    ConfigDataLocation location = ConfigDataLocation.valueOf("other.properties");
    this.resolver = new StandardConfigDataLocationResolver(this.environmentBinder, this.resourceLoader);
    StandardConfigDataReference parentReference = new StandardConfigDataReference(
            ConfigDataLocation.valueOf("classpath:configdata/properties/application.properties"), null,
            "classpath:configdata/properties/application", null, "properties",
            new PropertiesPropertySourceLoader(), null);
    ClassPathResource parentResource = new ClassPathResource("configdata/properties/application.properties");
    StandardConfigDataResource parent = new StandardConfigDataResource(parentReference, parentResource);
    given(this.context.getParent()).willReturn(parent);
    List<StandardConfigDataResource> locations = this.resolver.resolve(this.context, location);
    assertThat(locations).hasSize(1);
    assertThat(locations).extracting(Object::toString)
            .contains("class path resource [configdata/properties/other.properties]");
  }

  @Test
  @WithResource(name = "config/specific.properties")
  @WithResource(name = "config/nested/3-third/testproperties.properties")
  void resolveWhenLocationIsRelativeAndDirectoryResolves() {
    this.environment.setProperty("app.config.name", "testproperties");
    ConfigDataLocation location = ConfigDataLocation.valueOf("nested/3-third/");
    this.resolver = new StandardConfigDataLocationResolver(this.environmentBinder, this.resourceLoader);
    StandardConfigDataReference parentReference = new StandardConfigDataReference(
            ConfigDataLocation.valueOf("optional:classpath:configdata/"), null, "classpath:config/specific", null,
            "properties", new PropertiesPropertySourceLoader(), null);
    ClassPathResource parentResource = new ClassPathResource("config/specific.properties");
    StandardConfigDataResource parent = new StandardConfigDataResource(parentReference, parentResource);
    given(this.context.getParent()).willReturn(parent);
    List<StandardConfigDataResource> locations = this.resolver.resolve(this.context, location);
    assertThat(locations).hasSize(1);
    assertThat(locations).extracting(Object::toString)
            .contains("class path resource [config/nested/3-third/testproperties.properties]");
  }

  @Test
  void resolveWhenLocationIsRelativeAndNoMatchingLoaderThrowsException() {
    ConfigDataLocation location = ConfigDataLocation.valueOf("application.other");
    StandardConfigDataReference parentReference = new StandardConfigDataReference(
            ConfigDataLocation.valueOf("classpath:configdata/properties/application.properties"), null,
            "configdata/properties/application", null, "properties", new PropertiesPropertySourceLoader(), null);
    ClassPathResource parentResource = new ClassPathResource("configdata/properties/application.properties");
    StandardConfigDataResource parent = new StandardConfigDataResource(parentReference, parentResource);
    given(this.context.getParent()).willReturn(parent);
    assertThatIllegalStateException().isThrownBy(() -> this.resolver.resolve(this.context, location))
            .withMessageStartingWith("Unable to load config data from 'application.other'")
            .satisfies((ex) -> assertThat(ex.getCause()).hasMessageStartingWith("File extension is not known"));
  }

  @Test
  @WithResource(name = "application-props-no-extension", content = "withnoextension=test")
  void resolveWhenLocationUsesOptionalExtensionSyntaxResolves() throws Exception {
    ConfigDataLocation location = ConfigDataLocation.valueOf("classpath:/application-props-no-extension[.properties]");
    List<StandardConfigDataResource> locations = this.resolver.resolve(this.context, location);
    assertThat(locations).hasSize(1);
    StandardConfigDataResource resolved = locations.get(0);
    assertThat(resolved.getResource().getName()).endsWith("application-props-no-extension");
    ConfigData loaded = new StandardConfigDataLoader().load(mock(ConfigDataLoaderContext.class), resolved);
    PropertySource<?> propertySource = loaded.getPropertySources().get(0);
    assertThat(propertySource.getProperty("withnoextension")).isEqualTo("test");
  }

  @Test
  @WithResource(name = "application-props-no-extension", content = "withnoextension=test")
  void resolveWhenLocationUsesOptionalExplicitExtensionSyntaxResolves() throws Exception {
    var location = ConfigDataLocation.valueOf("classpath:/application-props-no-extension[extension=.properties]");
    var locations = this.resolver.resolve(this.context, location);
    assertThat(locations).hasSize(1);
    var resolved = locations.get(0);
    assertThat(resolved.getResource().getName()).endsWith("application-props-no-extension");
    var loaded = new StandardConfigDataLoader().load(mock(ConfigDataLoaderContext.class), resolved);
    assertThat(loaded.getPropertySources().get(0).getProperty("withnoextension")).isEqualTo("test");
  }

  @Test
  @WithResource(name = "utf-8.properties", content = "smiley=😃")
  void resolveWhenLocationUsesEncodingSyntaxResolves() throws IOException {
    var location = ConfigDataLocation.valueOf("classpath:utf-8.properties[encoding=utf-8]");
    var locations = this.resolver.resolve(this.context, location);
    assertThat(locations).hasSize(1);
    var resolved = locations.get(0);
    assertThat(resolved.getReference().encoding).isEqualTo(StandardCharsets.UTF_8);
    var loaded = new StandardConfigDataLoader().load(mock(ConfigDataLoaderContext.class), resolved);
    assertThat(loaded.getPropertySources().get(0).getProperty("smiley")).isEqualTo("😃");
  }

  @Test
  @WithResource(name = "config[a]/unicode", content = "name=中文")
  void resolveWhenLocationCombinesExtensionEncodingAndPathBrackets() throws IOException {
    var location = ConfigDataLocation.valueOf("classpath:config[a]/unicode[extension=.properties][encoding=utf-8]");
    var locations = this.resolver.resolve(this.context, location);
    assertThat(locations).hasSize(1);
    var loaded = new StandardConfigDataLoader().load(mock(ConfigDataLoaderContext.class), locations.get(0));
    assertThat(loaded.getPropertySources().get(0).getProperty("name")).isEqualTo("中文");
  }

  @Test
  @WithResource(name = "application-dev.properties")
  void resolveProfileSpecificReturnsProfileSpecificFiles() {
    ConfigDataLocation location = ConfigDataLocation.valueOf("classpath:/");
    this.environment.setActiveProfiles("dev");
    Profiles profiles = new Profiles(this.environment, this.environmentBinder, Collections.emptyList());
    List<StandardConfigDataResource> locations = this.resolver.resolveProfileSpecific(this.context, location,
            profiles);
    assertThat(locations).hasSize(1);
    assertThat(locations).extracting(Object::toString)
            .containsExactly("class path resource [application-dev.properties]");
  }

  @Test
  @WithResource(name = "config[a]/application.properties", content = "brackets=test")
  void resolveWhenLocationContainsBracketsResolves() throws IOException {
    ConfigDataLocation location = ConfigDataLocation.valueOf("classpath:config[a]/application.properties");
    List<StandardConfigDataResource> locations = this.resolver.resolve(this.context, location);
    assertThat(locations).hasSize(1);
    ConfigData loaded = new StandardConfigDataLoader().load(mock(ConfigDataLoaderContext.class), locations.get(0));
    PropertySource<?> propertySource = loaded.getPropertySources().get(0);
    assertThat(propertySource.getProperty("brackets")).isEqualTo("test");
  }

  @Test
  void resolveProfileSpecificWhenLocationIsFileReturnsEmptyList() {
    ConfigDataLocation location = ConfigDataLocation.valueOf("classpath:/configdata/properties/application.properties");
    Profiles profiles = mock(Profiles.class);
    given(profiles.iterator()).willReturn(Collections.emptyIterator());
    given(profiles.getActive()).willReturn(Collections.singletonList("dev"));
    List<StandardConfigDataResource> locations = this.resolver.resolveProfileSpecific(this.context, location,
            profiles);
    assertThat(locations).isEmpty();
  }

  @Test
  void resolveWhenOptionalAndLoaderIsUnknownShouldNotFail() {
    ConfigDataLocation location = ConfigDataLocation.valueOf("optional:some-unknown-loader:dummy.properties");
    assertThatNoException().isThrownBy(() -> this.resolver.resolve(this.context, location));
  }

  @Test
  void resolveWhenOptionalAndLoaderIsUnknownAndExtensionIsUnknownShouldNotFail() {
    ConfigDataLocation location = ConfigDataLocation
            .valueOf("optional:some-unknown-loader:dummy.some-unknown-extension");
    assertThatNoException().isThrownBy(() -> this.resolver.resolve(this.context, location));
  }

  @Test
  void resolveWhenOptionalAndExtensionIsUnknownShouldNotFail() {
    ConfigDataLocation location = ConfigDataLocation.valueOf("optional:file:dummy.some-unknown-extension");
    assertThatNoException().isThrownBy(() -> this.resolver.resolve(this.context, location));
  }

  @Test
  void resolveProfileSpecificWhenProfileIsValidShouldNotThrowException() {
    ConfigDataLocation location = ConfigDataLocation.valueOf("classpath:/configdata/properties/");
    this.environment.setActiveProfiles("dev-test_123");
    Profiles profiles = new Profiles(this.environment, this.environmentBinder, Collections.emptyList());
    assertThatNoException()
            .isThrownBy(() -> this.resolver.resolveProfileSpecific(this.context, location, profiles));
  }

  @Test
  void resolveProfileSpecificWithNonAsciiCharactersShouldNotThrowException() {
    ConfigDataLocation location = ConfigDataLocation.valueOf("classpath:/configdata/properties/");
    this.environment.setActiveProfiles("dev-테스트_123");
    Profiles profiles = new Profiles(this.environment, this.environmentBinder, Collections.emptyList());
    assertThatNoException()
            .isThrownBy(() -> this.resolver.resolveProfileSpecific(this.context, location, profiles));
  }

  @Test
  void resolveProfileSpecificWithAdditionalValidProfilesShouldNotThrowException() {
    ConfigDataLocation location = ConfigDataLocation.valueOf("classpath:/configdata/properties/");
    this.environment.setActiveProfiles("dev-test");
    Profiles profiles = new Profiles(this.environment, this.environmentBinder, List.of("prod-test", "stage-test"));
    assertThatNoException()
            .isThrownBy(() -> this.resolver.resolveProfileSpecific(this.context, location, profiles));
  }

  @Test
  void resolveProfileSpecificWithAdditionalAllowedCharacters() {
    ConfigDataLocation location = ConfigDataLocation.valueOf("classpath:/configdata/properties/");
    Profiles profiles = new Profiles(this.environment, this.environmentBinder, List.of("dev.test+user@example"));
    assertThatNoException().isThrownBy(() -> this.resolver.resolveProfileSpecific(this.context, location, profiles));
  }

  @Test
  void resolveProfileSpecificWhenValidationDisabled() {
    ConfigDataLocation location = ConfigDataLocation.valueOf("classpath:/configdata/properties/");
    this.environment.setProperty("infra.profiles.validate", "false");
    Profiles profiles = new Profiles(this.environment, this.environmentBinder, List.of("_dev"));
    assertThatNoException().isThrownBy(() -> this.resolver.resolveProfileSpecific(this.context, location, profiles));
  }

  private String filePath(Path path) {
    return "file [%s]".formatted(path);
  }

}
