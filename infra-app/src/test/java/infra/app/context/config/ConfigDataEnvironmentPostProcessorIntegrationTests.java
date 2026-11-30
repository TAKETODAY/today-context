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

import org.assertj.core.api.Condition;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import infra.app.Application;
import infra.app.ApplicationType;
import infra.app.TestApplicationEnvironment;
import infra.context.ApplicationContext;
import infra.context.ConfigurableApplicationContext;
import infra.context.annotation.Configuration;
import infra.context.properties.bind.BindContext;
import infra.context.properties.bind.BindException;
import infra.context.properties.bind.BindHandler;
import infra.context.properties.bind.Bindable;
import infra.context.properties.bind.Binder;
import infra.context.properties.source.ConfigurationProperty;
import infra.context.properties.source.ConfigurationPropertyName;
import infra.core.env.ConfigurableEnvironment;
import infra.core.env.MapPropertySource;
import infra.core.env.Profiles;
import infra.core.env.SimpleCommandLinePropertySource;
import infra.core.env.StandardEnvironment;
import infra.core.io.ByteArrayResource;
import infra.core.io.ClassPathResource;
import infra.core.io.Resource;
import infra.core.io.ResourceLoader;
import infra.origin.Origin;
import infra.test.classpath.resources.ResourcePath;
import infra.test.classpath.resources.ResourcesRoot;
import infra.test.classpath.resources.WithResource;
import infra.test.classpath.resources.WithResourceDirectory;
import infra.util.FileCopyUtils;
import infra.util.ObjectUtils;
import infra.util.StringUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNoException;

/**
 * Integration tests for {@link ConfigDataEnvironmentPostProcessor}.
 *
 * @author Madhura Bhave
 * @author Phillip Webb
 */
class ConfigDataEnvironmentPostProcessorIntegrationTests {

  private static final String APPLICATION_PROPERTIES = """
      foo: bucket
      value: 1234
      my.property: fromapplicationproperties
      sample.app.test.prop: *
      my.placeholder: ${my.fallback}
      duplicate=properties
      """;

  private static final String TESTPROPERTIES = """
      my.property=frompropertiesfile
      the.property=frompropertiesfile
      """;

  private static final String TESTPROFILES = """
      ---
      my:
        property: fromyamlfile
        other: notempty
      ---
      app.config.activate.on-profile: dev
      my:
        property: fromdevprofile
      ---
      app.config.activate.on-profile: other
      my:
        property: fromotherprofile
      """;

  private static final String MULTI_DOCUMENT_PROFILES = """
      ---
      my:
        property: fromyamlfile
        other: notempty
      ---
      app.config.activate.on-profile: dev
      my:
        property: fromdevprofile
      dev:
        property: devproperty
      ---
      app.config.activate.on-profile: other
      my:
        property: fromotherprofile
      ---
      app.config.activate.on-profile: prod
      app.config.import: file:./non-existent.yml
      """;

  private static final String ENABLEPROFILE = """
      infra.profiles.active=myprofile
      my.property=frompropertiesfile
      the.property=frompropertiesfile
      one.more=${my.property}
      """;

  private static final String ENABLEPROFILE_OTHER = "other.property=fromotherpropertiesfile";

  private static final String ENABLEPROFILE_MYPROFILE = """
      my.property=fromprofilepropertiesfile
      the.property=fromprofilepropertiesfile
      """;

  private static final String TESTPROFILEEXPRESSION = """
      ---
      my:
        property: fromyamlfile
      ---
      app.config.activate.on-profile: dev & other
      my:
        property: devandother
      ---
      app.config.activate.on-profile: (dev | other) & another
      my:
        property: devorotherandanother
      ---
      """;

  private static final String TESTNEGATEDPROFILES = """
      ---
      my:
        property: fromyamlfile
        other: notempty
      ---
      app.config.activate.on-profile: dev
      my:
        property: fromdevprofile
      ---
      app.config.activate.on-profile: other
      my:
        property: fromotherprofile
      ---
      app.config.activate.on-profile: "!other"
      my:
        property: fromnototherprofile
        notother: foo
      """;

  private static final String SPECIFICLOCATION = """
      my.property=fromspecificlocation
      the.property=fromspecificlocation
      """;

  private static final String OVERRIDE = """
      foo=bar
      bar=override
      SPAM=BUCKET
      THE_NAME=NAME
      """;

  private static final String SOME = """
      foo=spam
      bar=some
      spam=bucket
      the-name=name
      """;

  private static final String APPLICATION_IMPORT_WITH_PLACEHOLDER = """
      my.import=application-import-with-placeholder-imported
      app.config.import=classpath:${my.import}.properties
      """;

  private static final String APPLICATION_IMPORT_WITH_PROFILE_VARIANT_IMPORTED = "my.value=application-import-with-profile-variant-imported";

  private static final String APPLICATION_IMPORT_WITH_PROFILE_VARIANT_IMPORTED_DEV = "my.value=application-import-with-profile-variant-imported-dev";

  private Application application;

  @TempDir
  public File temp;

  @BeforeEach
  void setup() {
    this.application = new Application(Config.class);
    this.application.setApplicationType(ApplicationType.NORMAL);
  }

  @AfterEach
  void clearProperties() {
    System.clearProperty("the.property");
  }

  @Test
  void runWhenUsingCustomResourceLoader() {
    this.application.setResourceLoader(new ResourceLoader() {

      @Override
      public Resource getResource(String location) {
        if (location.equals("classpath:/custom.properties")) {
          return new ByteArrayResource("the.property: fromcustom".getBytes(), location);
        }
        return new ClassPathResource("doesnotexist");
      }

      @Override
      public ClassLoader getClassLoader() {
        return getClass().getClassLoader();
      }

    });
    ConfigurableApplicationContext context = this.application.run("--app.config.name=custom");
    String property = context.getEnvironment().getProperty("the.property");
    assertThat(property).isEqualTo("fromcustom");
  }

  @Test
  @WithResource(name = "application.properties", content = APPLICATION_PROPERTIES)
  void runLoadsApplicationPropertiesOnClasspath() {
    ConfigurableApplicationContext context = this.application.run();
    String property = context.getEnvironment().getProperty("foo");
    assertThat(property).isEqualTo("bucket");
  }

  @Test
  @WithResource(name = "customapplication.yml", content = "yamlkey: yamlvalue")
  void runLoadsApplicationYamlOnClasspath() {
    ConfigurableApplicationContext context = this.application.run("--app.config.name=customapplication");
    String property = context.getEnvironment().getProperty("yamlkey");
    assertThat(property).isEqualTo("yamlvalue");
  }

  @Test
  @WithResource(name = "testproperties.properties", content = TESTPROPERTIES)
  void runLoadsFileWithCustomName() {
    ConfigurableApplicationContext context = this.application.run("--app.config.name=testproperties");
    String property = context.getEnvironment().getProperty("the.property");
    assertThat(property).isEqualTo("frompropertiesfile");
  }

  @Test
  @WithResource(name = "application.properties", content = APPLICATION_PROPERTIES)
  @WithResource(name = "application.yml", content = "duplicate: yaml")
  void runWhenPropertiesAndYamlShouldPreferProperties() {
    ConfigurableApplicationContext context = this.application.run();
    String property = context.getEnvironment().getProperty("duplicate");
    assertThat(property).isEqualTo("properties");
  }

  @Test
  @WithResource(name = "moreproperties.properties", content = """
      my.property=frommorepropertiesfile
      the.property=frommorepropertiesfile
      """)
  @WithResource(name = "testproperties.properties", content = TESTPROPERTIES)
  void runWhenMultipleCustomNamesLoadsEachName() {
    ConfigurableApplicationContext context = this.application
            .run("--app.config.name=moreproperties,testproperties");
    String property = context.getEnvironment().getProperty("the.property");
    assertThat(property).isEqualTo("frompropertiesfile");
  }

  @Test
  @WithResource(name = "testprofiles.yml", content = TESTPROFILES)
  @WithResource(name = "testprofiles-default.properties", content = "my.property=fromdefaultpropertiesfile")
  void runWhenNoActiveProfilesLoadsDefaultProfileFile() {
    ConfigurableApplicationContext context = this.application.run("--app.config.name=testprofiles");
    String property = context.getEnvironment().getProperty("my.property");
    assertThat(property).isEqualTo("fromdefaultpropertiesfile");
  }

  @Test
  @WithResource(name = "configdata/profiles/testprofilesdocument.yml", content = """
      ---
      my:
        property: fromyamlfile
        other: notempty
      ---
      app.config.activate.on-profile: thedefault
      my:
        property: fromdefaultprofile
      ---
      app.config.activate.on-profile: other
      my:
        property: fromotherprofile
      """)
  void runWhenActiveProfilesDoesNotLoadDefault() {
    ConfigurableApplicationContext context = this.application.run("--app.config.name=testprofilesdocument",
            "--app.config.location=classpath:configdata/profiles/", "--infra.profiles.default=thedefault",
            "--infra.profiles.active=other");
    String property = context.getEnvironment().getProperty("my.property");
    assertThat(property).isEqualTo("fromotherprofile");
  }

  @Test
  @WithResource(name = "testprofiles.yml", content = TESTPROFILES)
  @WithResource(name = "testprofiles-thedefault.properties", content = """
      my.property=fromdefaultpropertiesfile
      the.property=fromdefaultpropertiesfile
      """)
  void runWhenHasCustomDefaultProfileLoadsDefaultProfileFile() {
    ConfigurableApplicationContext context = this.application.run("--app.config.name=testprofiles",
            "--infra.profiles.default=thedefault");
    String property = context.getEnvironment().getProperty("the.property");
    assertThat(property).isEqualTo("fromdefaultpropertiesfile");
  }

  @Test
  @WithResource(name = "application.properties", content = APPLICATION_PROPERTIES)
  @WithResource(name = "testproperties.properties", content = TESTPROPERTIES)
  void runWhenHasCustomInfraConfigLocationLoadsAllFromSpecifiedLocation() {
    ConfigurableApplicationContext context = this.application
            .run("--app.config.location=classpath:application.properties,classpath:testproperties.properties");
    String property1 = context.getEnvironment().getProperty("the.property");
    String property2 = context.getEnvironment().getProperty("my.property");
    String property3 = context.getEnvironment().getProperty("foo");
    assertThat(property1).isEqualTo("frompropertiesfile");
    assertThat(property2).isEqualTo("frompropertiesfile");
    assertThat(property3).isEqualTo("bucket");
  }

  @Test
  @WithResource(name = "application.properties", content = APPLICATION_PROPERTIES)
  @WithResource(name = "testproperties.properties", content = TESTPROPERTIES)
  void runWhenOneCustomLocationDoesNotExistLoadsOthers() {
    ConfigurableApplicationContext context = this.application.run(
            "--app.config.location=classpath:application.properties,classpath:testproperties.properties,optional:classpath:nonexistent.properties");
    String property = context.getEnvironment().getProperty("the.property");
    assertThat(property).isEqualTo("frompropertiesfile");
  }

  @Test
  @WithResource(name = "configdata/profiles/testprofiles.yml", content = MULTI_DOCUMENT_PROFILES)
  void runWhenProfileSpecificMandatoryLocationDoesNotExistShouldNotFail() {
    ConfigurableApplicationContext context = this.application.run("--app.config.name=testprofiles",
            "--app.config.location=classpath:configdata/profiles/");
    String property = context.getEnvironment().getProperty("my.property");
    assertThat(property).isEqualTo("fromyamlfile");
  }

  @Test
  @WithResource(name = "configdata/profiles/testprofiles.yml", content = MULTI_DOCUMENT_PROFILES)
  void runWhenProfileSpecificMandatoryLocationDoesNotExistShouldFailWhenProfileActive() {
    this.application.setAdditionalProfiles("prod");
    assertThatExceptionOfType(ConfigDataResourceNotFoundException.class).isThrownBy(() -> this.application
            .run("--app.config.name=testprofiles", "--app.config.location=classpath:configdata/profiles/"));
  }

  @Test
  @WithResource(name = "enableprofile.properties", content = ENABLEPROFILE)
  @WithResource(name = "enableother.properties", content = """
      infra.profiles.active=other
      my.property=fromenableotherpropertiesfile
      one.more=${my.property}
      """)
  @WithResource(name = "enableprofile-other.properties", content = ENABLEPROFILE_OTHER)
  void runWhenHasActiveProfilesFromMultipleLocationsActivatesProfileFromOneLocation() {
    ConfigurableApplicationContext context = this.application
            .run("--app.config.location=classpath:enableprofile.properties,classpath:enableother.properties");
    ConfigurableEnvironment environment = context.getEnvironment();
    assertThat(environment.getActiveProfiles()).containsExactly("other");
    String property = environment.getProperty("other.property");
    assertThat(property).isEqualTo("fromotherpropertiesfile");
  }

  @Test
  @WithResource(name = "enabletwoprofiles.properties", content = """
      infra.profiles.active=myprofile,another
      my.property=fromtwopropertiesfile
      """)
  @WithResource(name = "enableprofile.properties", content = ENABLEPROFILE)
  @WithResource(name = "enableprofile-myprofile.properties", content = ENABLEPROFILE_MYPROFILE)
  void runWhenHasActiveProfilesFromMultipleAdditionaLocationsWithOneSwitchedOffLoadsExpectedProperties() {
    ConfigurableApplicationContext context = this.application.run(
            "--app.config.additional-location=classpath:enabletwoprofiles.properties,classpath:enableprofile.properties");
    ConfigurableEnvironment environment = context.getEnvironment();
    assertThat(environment.getActiveProfiles()).containsExactly("myprofile");
    String property = environment.getProperty("my.property");
    assertThat(property).isEqualTo("fromprofilepropertiesfile");
  }

  @Test
  @WithResource(name = "application.properties", content = APPLICATION_PROPERTIES)
  void runWhenHaslocalFileLoadsWithLocalFileTakingPrecedenceOverClasspath() throws Exception {
    File localFile = new File(new File("."), "application.properties");
    assertThat(localFile.exists()).isFalse();
    try {
      Properties properties = new Properties();
      properties.put("my.property", "fromlocalfile");
      try (OutputStream outputStream = new FileOutputStream(localFile)) {
        properties.store(outputStream, "");
      }
      ConfigurableApplicationContext context = this.application.run();
      String property = context.getEnvironment().getProperty("my.property");
      assertThat(property).isEqualTo("fromlocalfile");
    }
    finally {
      localFile.delete();
    }
  }

  @Test
  @WithResource(name = "testproperties.properties", content = TESTPROPERTIES)
  void runWhenHasCommandLinePropertiesLoadsWithCommandLineTakingPrecedence() {
    StandardEnvironment environment = new StandardEnvironment();
    environment.getPropertySources()
            .addFirst(new SimpleCommandLinePropertySource("--the.property=fromcommandline"));
    this.application.setEnvironment(environment);
    ConfigurableApplicationContext context = this.application.run("--app.config.name=testproperties");
    String property = context.getEnvironment().getProperty("the.property");
    assertThat(property).isEqualTo("fromcommandline");
  }

  @Test
  @WithResource(name = "testproperties.properties", content = TESTPROPERTIES)
  void runWhenHasSystemPropertyLoadsWithSystemPropertyTakingPrecedence() {
    System.setProperty("the.property", "fromsystem");
    ConfigurableApplicationContext context = this.application.run("--app.config.name=testproperties");
    String property = context.getEnvironment().getProperty("the.property");
    assertThat(property).isEqualTo("fromsystem");
  }

  @Test
  void runWhenHasDefaultPropertiesIncludesDefaultPropertiesLast() {
    this.application.setDefaultProperties(Collections.singletonMap("my.fallback", "foo"));
    ConfigurableApplicationContext context = this.application.run();
    String property = context.getEnvironment().getProperty("my.fallback");
    assertThat(property).isEqualTo("foo");
  }

  @Test
  @WithResource(name = "testproperties.properties", content = TESTPROPERTIES)
  void runWhenHasDefaultPropertiesWithConfigLocationConfigurationLoadsExpectedProperties() {
    this.application.setDefaultProperties(Collections.singletonMap("app.config.name", "testproperties"));
    ConfigurableApplicationContext context = this.application.run();
    String property = context.getEnvironment().getProperty("the.property");
    assertThat(property).isEqualTo("frompropertiesfile");
  }

  @Test
  @WithResource(name = "enableprofile.properties", content = ENABLEPROFILE)
  void runWhenHasActiveProfilesFromDefaultPropertiesAndFileLoadsWithFileTakingPrecedence() {
    this.application.setDefaultProperties(Collections.singletonMap("infra.profiles.active", "dev"));
    ConfigurableApplicationContext context = this.application.run("--app.config.name=enableprofile");
    assertThat(context.getEnvironment().getActiveProfiles()).containsExactly("myprofile");
  }

  @Test
  @WithResource(name = "application-other.properties", content = "my.property=fromotherpropertiesfile")
  void runWhenProgrammaticallySetProfilesLoadsWithSetProfilesTakePrecedenceOverDefaultProfile() {
    this.application.setAdditionalProfiles("other");
    ConfigurableApplicationContext context = this.application.run();
    String property = context.getEnvironment().getProperty("my.property");
    assertThat(property).isEqualTo("fromotherpropertiesfile");
  }

  @Test
  @WithResource(name = "application-other.properties", content = "my.property=fromotherpropertiesfile")
  @WithResource(name = "application-dev.properties", content = "my.property=fromdevpropertiesfile")
  void runWhenTwoProfilesSetProgrammaticallyLoadsWithPreservedProfileOrder() {
    this.application.setAdditionalProfiles("other", "dev");
    ConfigurableApplicationContext context = this.application.run();
    String property = context.getEnvironment().getProperty("my.property");
    assertThat(property).isEqualTo("fromdevpropertiesfile");
  }

  @Test
  @WithResource(name = "enableprofile.properties", content = ENABLEPROFILE)
  @WithResource(name = "enableprofile-myprofile.properties", content = ENABLEPROFILE_MYPROFILE)
  @WithResource(name = "enableprofile-other.properties", content = ENABLEPROFILE_OTHER)
  void runWhenProfilesPresentBeforeConfigFileProcessingAugmentsProfileActivatedByConfigFile() {
    this.application.setAdditionalProfiles("other");
    ConfigurableApplicationContext context = this.application.run("--app.config.name=enableprofile");
    assertThat(context.getEnvironment().getActiveProfiles()).containsExactly("other", "myprofile");
    String property = context.getEnvironment().getProperty("other.property");
    assertThat(property).isEqualTo("fromotherpropertiesfile");
    property = context.getEnvironment().getProperty("the.property");
    assertThat(property).isEqualTo("fromprofilepropertiesfile");
  }

  @Test
  @WithResource(name = "enableprofile.properties", content = ENABLEPROFILE)
  @WithResource(name = "enableprofile-myprofile.properties", content = ENABLEPROFILE_MYPROFILE)
  void runWhenProfilePropertiesUsedInPlaceholdersLoadsWithResolvedPlaceholders() {
    ConfigurableApplicationContext context = this.application.run("--app.config.name=enableprofile");
    String property = context.getEnvironment().getProperty("one.more");
    assertThat(property).isEqualTo("fromprofilepropertiesfile");
  }

  @Test
  @WithResource(name = "application-dev.properties", content = "my.property=fromdevpropertiesfile")
  @WithResource(name = "application-other.properties", content = "my.property=fromotherpropertiesfile")
  void runWhenDuplicateProfileSetProgrammaticallyAndViaPropertyLoadsWithProfiles() {
    this.application.setAdditionalProfiles("dev");
    ConfigurableApplicationContext context = this.application.run("--infra.profiles.active=dev,other");
    assertThat(context.getEnvironment().getActiveProfiles()).contains("dev", "other");
    assertThat(context.getEnvironment().getProperty("my.property")).isEqualTo("fromotherpropertiesfile");
  }

  @Test
  @WithResource(name = "application-dev.properties", content = "my.property=fromdevpropertiesfile")
  @WithResource(name = "application-other.properties", content = "my.property=fromotherpropertiesfile")
  void runWhenProfilesActivatedViaBracketNotationSetsProfiles() {
    ConfigurableApplicationContext context = this.application.run("--infra.profiles.active[0]=dev",
            "--infra.profiles.active[1]=other");
    assertThat(context.getEnvironment().getActiveProfiles()).contains("dev", "other");
    assertThat(context.getEnvironment().getProperty("my.property")).isEqualTo("fromotherpropertiesfile");
  }

  @Test
  @WithResource(name = "configdata/profiles/testprofiles.yml", content = MULTI_DOCUMENT_PROFILES)
  void loadWhenProfileInMultiDocumentFilesLoadsExpectedProperties() {
    this.application.setAdditionalProfiles("dev");
    ConfigurableApplicationContext context = this.application.run("--app.config.name=testprofiles",
            "--app.config.location=classpath:configdata/profiles/");
    String property = context.getEnvironment().getProperty("my.property");
    assertThat(property).isEqualTo("fromdevprofile");
    property = context.getEnvironment().getProperty("my.other");
    assertThat(property).isEqualTo("notempty");
  }

  @Test
  @WithResource(name = "configdata/profiles/testprofiles.yml", content = MULTI_DOCUMENT_PROFILES)
  void runWhenMultipleActiveProfilesWithMultiDocumentFilesLoadsInOrderOfDocument() {
    this.application.setAdditionalProfiles("other", "dev");
    ConfigurableApplicationContext context = this.application.run("--app.config.name=testprofiles",
            "--app.config.location=classpath:configdata/profiles/");
    String property = context.getEnvironment().getProperty("my.property");
    assertThat(property).isEqualTo("fromotherprofile");
    property = context.getEnvironment().getProperty("my.other");
    assertThat(property).isEqualTo("notempty");
    property = context.getEnvironment().getProperty("dev.property");
    assertThat(property).isEqualTo("devproperty");
  }

  @Test
  @WithResource(name = "configdata/profiles/testprofileexpression.yml", content = TESTPROFILEEXPRESSION)
  void runWhenHasAndProfileExpressionLoadsExpectedProperties() {
    assertProfileExpression("devandother", "dev", "other");
  }

  @Test
  @WithResource(name = "configdata/profiles/testprofileexpression.yml", content = TESTPROFILEEXPRESSION)
  void runWhenHasComplexProfileExpressionsLoadsExpectedProperties() {
    assertProfileExpression("devorotherandanother", "dev", "another");
  }

  @Test
  @WithResource(name = "configdata/profiles/testprofileexpression.yml", content = TESTPROFILEEXPRESSION)
  void runWhenProfileExpressionsDoNotMatchLoadsExpectedProperties() {
    assertProfileExpression("fromyamlfile", "dev");
  }

  @Test
  @WithResource(name = "configdata/profiles/testnegatedprofiles.yml", content = TESTNEGATEDPROFILES)
  void runWhenHasNegatedProfilesLoadsExpectedProperties() {
    ConfigurableApplicationContext context = this.application.run("--app.config.name=testnegatedprofiles",
            "--app.config.location=classpath:configdata/profiles/");
    String property = context.getEnvironment().getProperty("my.property");
    assertThat(property).isEqualTo("fromnototherprofile");
    property = context.getEnvironment().getProperty("my.notother");
    assertThat(property).isEqualTo("foo");
  }

  @Test
  @WithResource(name = "configdata/profiles/testnegatedprofiles.yml", content = TESTNEGATEDPROFILES)
  void runWhenHasNegatedProfilesWithProfileActiveLoadsExpectedProperties() {
    this.application.setAdditionalProfiles("other");
    ConfigurableApplicationContext context = this.application.run("--app.config.name=testnegatedprofiles",
            "--app.config.location=classpath:configdata/profiles/");
    String property = context.getEnvironment().getProperty("my.property");
    assertThat(property).isEqualTo("fromotherprofile");
    property = context.getEnvironment().getProperty("my.notother");
    assertThat(property).isNull();
  }

  @Test
  @WithResource(name = "configdata/profiles/testsetprofiles.yml", content = """
      ---
      infra:
        profiles:
          active: dev
      my:
        property: fromyamlfile
      ---
      app.config.activate.on-profile: dev
      my:
        property: fromdevprofile
      """)
  void runWhenHasActiveProfileConfigurationInMultiDocumentFileLoadsInExpectedOrder() {
    ConfigurableApplicationContext context = this.application.run("--app.config.name=testsetprofiles",
            "--app.config.location=classpath:configdata/profiles/");
    assertThat(context.getEnvironment().getActiveProfiles()).containsExactly("dev");
    String property = context.getEnvironment().getProperty("my.property");
    assertThat(context.getEnvironment().getActiveProfiles()).contains("dev");
    assertThat(property).isEqualTo("fromdevprofile");
    assertThat(context.getEnvironment().getPropertySources()).extracting("name").contains(
            "Config resource 'class path resource [configdata/profiles/testsetprofiles.yml]' via location 'classpath:configdata/profiles/' (document #0)",
            "Config resource 'class path resource [configdata/profiles/testsetprofiles.yml]' via location 'classpath:configdata/profiles/' (document #1)");
  }

  @Test
  @WithResource(name = "testsetmultiprofiles.yml", content = """
      ---
      infra:
        profiles:
          active: dev,healthcheck
      """)
  void runWhenHasYamlWithCommaSeparatedMultipleProfilesLoadsExpectedProperties() {
    ConfigurableApplicationContext context = this.application.run("--app.config.name=testsetmultiprofiles");
    assertThat(context.getEnvironment().getActiveProfiles()).containsExactly("dev", "healthcheck");
  }

  @Test
  @WithResource(name = "testsetmultiprofileslist.yml", content = """
      ---
      infra:
        profiles:
          active:
            - dev
            - healthcheck
      """)
  void runWhenHasYamlWithListProfilesLoadsExpectedProperties() {
    ConfigurableApplicationContext context = this.application.run("--app.config.name=testsetmultiprofileslist");
    assertThat(context.getEnvironment().getActiveProfiles()).containsExactly("dev", "healthcheck");
  }

  @Test
  @WithResource(name = "testsetmultiprofileswhitespace.yml", content = """
      ---
      infra:
        profiles:
          active: dev, healthcheck
      """)
  void loadWhenHasWhitespaceTrims() {
    ConfigurableApplicationContext context = this.application
            .run("--app.config.name=testsetmultiprofileswhitespace");
    assertThat(context.getEnvironment().getActiveProfiles()).containsExactly("dev", "healthcheck");
  }

  @Test
  @WithResource(name = "specificlocation.properties", content = SPECIFICLOCATION)
  void loadWhenHasConfigLocationAsFile(@ResourcePath("specificlocation.properties") Path resource) {
    String location = "file:" + resource;

    ConfigurableApplicationContext context = this.application.run("--app.config.location=" + location);
    assertThat(context.getEnvironment())
            .has(matchingPropertySource("Config resource 'file [" + resource + "]' via location '" + location + "'"));
  }

  @Test
  @WithResource(name = "specificlocation.properties", content = SPECIFICLOCATION)
  void loadWhenHasRelativeConfigLocationUsesFileLocation(@ResourcePath("specificlocation.properties") Path resource) {
    String location = Path.of("").toAbsolutePath().relativize(resource).toString();
    ConfigurableApplicationContext context = this.application.run("--app.config.location=" + location);
    assertThat(context.getEnvironment()).has(matchingPropertySource("Config resource 'file [" + location
            + "]' via location '" + location + "'"));
  }

  @Test
  @WithResource(name = "application-dev.properties", content = "my.property=fromdevpropertiesfile")
  @WithResource(name = "application-customdefault.properties", content = "customdefault=true")
  void loadWhenCustomDefaultProfileAndActiveFromPreviousSourceDoesNotActivateDefault() {
    ConfigurableApplicationContext context = this.application.run("--infra.profiles.default=customdefault",
            "--infra.profiles.active=dev");
    String property = context.getEnvironment().getProperty("my.property");
    assertThat(property).isEqualTo("fromdevpropertiesfile");
    assertThat(context.getEnvironment().containsProperty("customdefault")).isFalse();
  }

  @Test
  @WithResource(name = "configdata/profiles/customprofile.properties", content = """
      infra.profiles.active=customdefault
      customprofile=true
      """)
  @WithResource(name = "configdata/profiles/customprofile-customdefault.properties", content = """
      customprofile-customdefault=true
      """)
  void runWhenCustomDefaultProfileSameAsActiveFromFileActivatesProfile() {
    ConfigurableApplicationContext context = this.application.run(
            "--app.config.location=classpath:configdata/profiles/", "--infra.profiles.default=customdefault",
            "--app.config.name=customprofile");
    ConfigurableEnvironment environment = context.getEnvironment();
    assertThat(environment.containsProperty("customprofile")).isTrue();
    assertThat(environment.containsProperty("customprofile-customdefault")).isTrue();
    assertThat(environment.acceptsProfiles(Profiles.parse("customdefault"))).isTrue();
  }

  @Test
  @WithResource(name = "testactiveprofiles.properties", content = "infra.profiles.active=${activeProfile:propertiesfile}")
  void runWhenActiveProfilesCanBeConfiguredUsingPlaceholdersResolvedAgainstTheEnvironmentLoadsExpectedProperties() {
    ConfigurableApplicationContext context = this.application.run("--activeProfile=testPropertySource",
            "--app.config.name=testactiveprofiles");
    assertThat(context.getEnvironment().getActiveProfiles()).containsExactly("testPropertySource");
  }

  @Test
  @WithResource(name = "application.properties", content = APPLICATION_PROPERTIES)
  @WithResource(name = "override.properties", content = OVERRIDE)
  void runWhenHasAdditionalLocationLoadsWithAdditionalTakingPrecedenceOverDefaultLocation() {
    ConfigurableApplicationContext context = this.application
            .run("--app.config.additional-location=classpath:override.properties");
    assertThat(context.getEnvironment().getProperty("foo")).isEqualTo("bar");
    assertThat(context.getEnvironment().getProperty("value")).isEqualTo("1234");
  }

  @Test
  @WithResource(name = "application.properties", content = APPLICATION_PROPERTIES)
  @WithResource(name = "override.properties", content = OVERRIDE)
  @WithResource(name = "some.properties", content = SOME)
  void runWhenMultipleAdditionalLocationsLoadsWithLastWinning() {
    ConfigurableApplicationContext context = this.application
            .run("--app.config.additional-location=classpath:override.properties,classpath:some.properties");
    assertThat(context.getEnvironment().getProperty("foo")).isEqualTo("spam");
    assertThat(context.getEnvironment().getProperty("value")).isEqualTo("1234");
  }

  @Test
  @WithResource(name = "application.properties", content = APPLICATION_PROPERTIES)
  @WithResource(name = "override.properties", content = OVERRIDE)
  @WithResource(name = "some.properties", content = SOME)
  void runWhenAdditionalLocationAndLocationLoadsWithAdditionalTakingPrecedenceOverConfigured() {
    ConfigurableApplicationContext context = this.application.run(
            "--app.config.location=classpath:some.properties",
            "--app.config.additional-location=classpath:override.properties");
    assertThat(context.getEnvironment().getProperty("foo")).isEqualTo("bar");
    assertThat(context.getEnvironment().getProperty("value")).isNull();
  }

  @Test
  @WithResource(name = "application.custom")
  void runWhenPropertiesFromCustomPropertySourceLoaderShouldLoadFromCustomSource() {
    ConfigurableApplicationContext context = this.application.run();
    assertThat(context.getEnvironment().getProperty("customloader1")).isEqualTo("true");
  }

  @Test
  @WithResource(name = "gh17001.properties", content = "gh17001loaded=true")
  void runWhenCustomDefaultPropertySourceLoadsWithoutReplacingCustomSource() {
    // gh-17011
    Map<String, Object> source = new HashMap<>();
    source.put("mapkey", "mapvalue");
    MapPropertySource propertySource = new MapPropertySource("defaultProperties", source) {

      @Override
      public Object getProperty(String name) {
        if ("app.config.name".equals(name)) {
          return "gh17001";
        }
        return super.getProperty(name);
      }

    };
    StandardEnvironment environment = new StandardEnvironment();
    environment.getPropertySources().addFirst(propertySource);
    this.application.setEnvironment(environment);
    ConfigurableApplicationContext context = this.application.run();
    assertThat(context.getEnvironment().getProperty("mapkey")).isEqualTo("mapvalue");
    assertThat(context.getEnvironment().getProperty("gh17001loaded")).isEqualTo("true");
  }

  @Test
  void runWhenConfigLocationHasUnknownFileExtensionFailsFast() {
    String location = "classpath:application.unknown";
    assertThatIllegalStateException().isThrownBy(() -> this.application.run("--app.config.location=" + location))
            .withMessageContaining("Unable to load config data").withMessageContaining(location)
            .satisfies((ex) -> assertThat(ex.getCause()).hasMessageContaining("File extension is not known")
                    .hasMessageContaining("it must end in '/'"));
  }

  @Test
  void runWhenConfigLocationHasOptionalMissingDirectoryContinuesToLoad() {
    String location = "optional:classpath:application.unknown/";
    this.application.run("--app.config.location=" + location);
  }

  @Test
  void runWhenConfigLocationHasNonOptionalMissingFileDirectoryThrowsResourceNotFoundException() {
    File location = new File(this.temp, "application.unknown");
    assertThatExceptionOfType(ConfigDataLocationNotFoundException.class).isThrownBy(() -> this.application
            .run("--app.config.location=" + StringUtils.cleanPath(location.getAbsolutePath()) + "/"));
  }

  @Test
  void runWhenConfigLocationHasNonOptionalMissingClasspathDirectoryThrowsLocationNotFoundException() {
    String location = "classpath:application.unknown/";
    assertThatExceptionOfType(ConfigDataLocationNotFoundException.class)
            .isThrownBy(() -> this.application.run("--app.config.location=" + location));
  }

  @Test
  void runWhenConfigLocationHasNonOptionalEmptyFileDirectoryDoesNotThrowException() {
    File location = new File(this.temp, "application.empty");
    location.mkdirs();
    assertThatNoException().isThrownBy(() -> this.application
            .run("--app.config.location=" + StringUtils.cleanPath(location.getAbsolutePath()) + "/"));
  }

  @Test
  void runWhenConfigLocationHasMandatoryDirectoryThatDoesntExistThrowsException() {
    assertThatExceptionOfType(ConfigDataLocationNotFoundException.class).isThrownBy(
            () -> this.application.run("--app.config.location=" + StringUtils.cleanPath("invalid/")));
  }

  @Test
  @WithResource(name = "application.properties", content = "foo=bucket")
  void runWhenConfigLocationHasNonOptionalEmptyFileDoesNotThrowException() throws IOException {
    File location = new File(this.temp, "application.properties");
    FileCopyUtils.copy(new byte[0], location);
    assertThatNoException()
            .isThrownBy(() -> this.application.run("--app.config.location=classpath:/application.properties,"
                    + StringUtils.cleanPath(location.getAbsolutePath())));
  }

  @Test
  void runWhenResolvedIsOptionalDoesNotThrowException() {
    ApplicationContext context = this.application.run("--app.config.location=test:optionalresult");
    assertThat(context.getEnvironment().containsProperty("infra")).isFalse();
  }

  @Test
//  @Disabled("Disabled until infra.profiles suppport is dropped")
  @WithResource(name = "invalidproperty.properties", content = "infra.profiles=a")
  void runWhenUsingInvalidPropertyThrowsException() {
    assertThatExceptionOfType(InvalidConfigDataPropertyException.class).isThrownBy(
            () -> this.application.run("--app.config.location=classpath:invalidproperty.properties"));
  }

  @Test
  @WithResource(name = "application-import-with-placeholder.properties", content = APPLICATION_IMPORT_WITH_PLACEHOLDER)
  @WithResource(name = "application-import-with-placeholder-imported.properties", content = "my.value=iwasimported")
  void runWhenImportUsesPlaceholder() {
    ConfigurableApplicationContext context = this.application
            .run("--app.config.location=classpath:application-import-with-placeholder.properties");
    assertThat(context.getEnvironment().getProperty("my.value")).isEqualTo("iwasimported");
  }

  @Test
  @WithResource(name = "application-import-with-placeholder-in-document.properties", content = """
      my.import=application-import-with-placeholder-imported
      #---
      app.config.import=classpath:${my.import}.properties
      """)
  @WithResource(name = "application-import-with-placeholder-imported.properties", content = "my.value=iwasimported")
  void runWhenImportFromEarlierDocumentUsesPlaceholder() {
    ConfigurableApplicationContext context = this.application
            .run("--app.config.location=classpath:application-import-with-placeholder-in-document.properties");
    assertThat(context.getEnvironment().getProperty("my.value")).isEqualTo("iwasimported");
  }

  @Test
    // gh-26858
  @WithResource(name = "application-import-with-profile-variant.properties", content = """
      app.config.import=classpath:application-import-with-profile-variant-imported.properties
      my.value=application-import-with-profile-variant
      """)
  @WithResource(name = "application-import-with-profile-variant-dev.properties", content = """
      my.value=application-import-with-profile-variant-dev
      """)
  @WithResource(name = "application-import-with-profile-variant-imported.properties", content = APPLICATION_IMPORT_WITH_PROFILE_VARIANT_IMPORTED)
  @WithResource(name = "application-import-with-profile-variant-imported-dev.properties", content = APPLICATION_IMPORT_WITH_PROFILE_VARIANT_IMPORTED_DEV)
  void runWhenImportWithProfileVariantOrdersPropertySourcesCorrectly() {
    this.application.setAdditionalProfiles("dev");
    ConfigurableApplicationContext context = this.application
            .run("--app.config.location=classpath:application-import-with-profile-variant.properties");
    assertThat(context.getEnvironment().getProperty("my.value"))
            .isEqualTo("application-import-with-profile-variant-imported-dev");
  }

  @Test
  @WithResource(name = "application-import-with-profile-variant-and-direct-profile-import.properties", content = """
      app.config.import=classpath:application-import-with-profile-variant-imported.properties
      my.value=application-import-with-profile-variant-and-direct-profile-import
      """)
  @WithResource(name = "application-import-with-profile-variant-and-direct-profile-import-dev.properties", content = """
      app.config.import=classpath:application-import-with-profile-variant-imported-dev.properties
      my.value=application-import-with-profile-variant-and-direct-profile-import-dev
      """)
  @WithResource(name = "application-import-with-profile-variant-imported.properties", content = APPLICATION_IMPORT_WITH_PROFILE_VARIANT_IMPORTED)
  @WithResource(name = "application-import-with-profile-variant-imported-dev.properties", content = APPLICATION_IMPORT_WITH_PROFILE_VARIANT_IMPORTED_DEV)
  void runWhenImportWithProfileVariantAndDirectProfileImportOrdersPropertySourcesCorrectly() {
    this.application.setAdditionalProfiles("dev");
    ConfigurableApplicationContext context = this.application.run(
            "--app.config.location=classpath:application-import-with-profile-variant-and-direct-profile-import.properties");
    assertThat(context.getEnvironment().getProperty("my.value"))
            .isEqualTo("application-import-with-profile-variant-imported-dev");
  }

  @Test
  @WithResource(name = "application-import-with-placeholder-in-profile-document.properties", content = """
      my.import=application-import-with-placeholder-imported
      #---
      app.config.import=classpath:${my.import}.properties
      #---
      my.import=badbadbad
      app.config.activate.on-profile=missing
      """)
  @WithResource(name = "application-import-with-placeholder-imported.properties", content = "my.value=iwasimported")
  void runWhenHasPropertyInProfileDocumentThrowsException() {
    assertThatExceptionOfType(BindException.class).isThrownBy(() -> this.application.run(
                    "--app.config.location=classpath:application-import-with-placeholder-in-profile-document.properties"))
            .withCauseInstanceOf(InactiveConfigDataAccessException.class);
  }

  @Test
    // gh-29386
  @WithResource(name = "application-import-with-placeholder-in-earlier-profile-document.properties", content = """
      my.value=application-import-with-placeholder-in-earlier-profile-document
      #---
      my.import=application-import-with-placeholder-in-earlier-profile-document-imported
      app.config.activate.on-profile=missing
      #---
      app.config.import=classpath:${my.import}.properties
      """)
  @WithResource(name = "application-import-with-placeholder-in-earlier-profile-document-imported.properties", content = """
      my.value=application-import-with-placeholder-in-earlier-profile-document-imported
      """)
  void runWhenHasPropertyInEarlierProfileDocumentThrowsException() {
    assertThatExceptionOfType(BindException.class).isThrownBy(() -> this.application.run(
                    "--app.config.location=classpath:application-import-with-placeholder-in-earlier-profile-document.properties"))
            .withCauseInstanceOf(InactiveConfigDataAccessException.class);
  }

  @Test
    // gh-29386
  @WithResource(name = "application-import-with-placeholder-in-earlier-document.properties", content = """
      my.import=application-import-with-placeholder-in-earlier-document-imported
      #---
      my.value=should-be-ignored
      app.config.activate.on-profile=missing
      #---
      app.config.import=classpath:${my.import}.properties
      """)
  @WithResource(name = "application-import-with-placeholder-in-earlier-document-imported.properties", content = """
      my.value=application-import-with-placeholder-in-earlier-document-imported
      """)
  void runWhenHasPropertyInEarlierDocumentLoads() {
    ConfigurableApplicationContext context = this.application.run(
            "--app.config.location=classpath:application-import-with-placeholder-in-earlier-document.properties");
    assertThat(context.getEnvironment().getProperty("my.value"))
            .isEqualTo("application-import-with-placeholder-in-earlier-document-imported");
  }

  @Test
  void runWhenHasNonOptionalImportThrowsException() {
    assertThatExceptionOfType(ConfigDataResourceNotFoundException.class).isThrownBy(
            () -> this.application.run("--app.config.location=classpath:missing-appplication.properties"));
  }

  @Test
  void runWhenHasNonOptionalImportAndIgnoreNotFoundPropertyDoesNotThrowException() {
    this.application.run("--app.config.on-not-found=ignore",
            "--app.config.location=classpath:missing-appplication.properties");
  }

  @Test
  @WithResource(name = "application-include-profiles.properties", content = """
      infra.profiles.active=p1
      infra.profiles.include=p2
      #---
      infra.profiles.include=p3,p4
      #---
      infra.profiles.include=p5
      """)
  void runWhenHasIncludedProfilesActivatesProfiles() {
    ConfigurableApplicationContext context = this.application
            .run("--app.config.location=classpath:application-include-profiles.properties");
    assertThat(context.getEnvironment().getActiveProfiles()).containsExactlyInAnyOrder("p1", "p2", "p3", "p4",
            "p5");
  }

  @Test
  @WithResource(name = "application-include-profiles-with-placeholder.properties", content = """
      infra.profiles.active=p1
      infra.profiles.include=p2
      #---
      myprofile=p4
      infra.profiles.include=p3,${myprofile}
      #---
      myotherprofile=p5
      infra.profiles.include=${myotherprofile}
      """)
  void runWhenHasIncludedProfilesWithPlaceholderActivatesProfiles() {
    ConfigurableApplicationContext context = this.application
            .run("--app.config.location=classpath:application-include-profiles-with-placeholder.properties");
    assertThat(context.getEnvironment().getActiveProfiles()).containsExactlyInAnyOrder("p1", "p2", "p3", "p4",
            "p5");
  }

  @Test
  @WithResource(name = "application-include-profiles-in-profile-specific-document.properties", content = """
      infra.profiles.active=p1
      infra.profiles.include=p2
      #---
      app.config.activate.on-profile=p2
      infra.profiles.include=p3
      """)
  void runWhenHasIncludedProfilesWithProfileSpecificDocumentThrowsException() {
    assertThatExceptionOfType(InactiveConfigDataAccessException.class).isThrownBy(() -> this.application.run(
            "--app.config.location=classpath:application-include-profiles-in-profile-specific-document.properties"));
  }

  @Test
  @WithResource(name = "application-include-profiles-list-in-profile-specific-file-test.yml", content = """
      infra:
        profiles:
          include:
          - p
      """)
  void runWhenHasIncludedProfilesWithListSyntaxWithProfileSpecificDocumentThrowsException() {
    assertThatExceptionOfType(InvalidConfigDataPropertyException.class).isThrownBy(() -> this.application.run(
            "--app.config.name=application-include-profiles-list-in-profile-specific-file",
            "--infra.profiles.active=test"));
  }

  @Test
  @WithResource(name = "application-import-with-placeholder.properties", content = APPLICATION_IMPORT_WITH_PLACEHOLDER)
  @WithResource(name = "application-import-with-placeholder-imported.properties", content = "my.value=iwasimported")
  void runWhenImportingIncludesParentOrigin() {
    ConfigurableApplicationContext context = this.application
            .run("--app.config.location=classpath:application-import-with-placeholder.properties");
    Binder binder = Binder.get(context.getEnvironment());
    List<ConfigurationProperty> properties = new ArrayList<>();
    BindHandler bindHandler = new BindHandler() {

      @Override
      public Object onSuccess(ConfigurationPropertyName name, Bindable<?> target, BindContext context,
              Object result) {
        properties.add(context.getConfigurationProperty());
        return result;
      }

    };
    binder.bind("my.value", Bindable.of(String.class), bindHandler);
    assertThat(properties).hasSize(1);
    Origin origin = properties.get(0).getOrigin();
    assertThat(origin.toString()).contains("application-import-with-placeholder-imported");
    assertThat(origin.getParent().toString()).contains("application-import-with-placeholder");
  }

  @Test
  @WithResource(name = "config/1-first/testproperties.properties", content = "first.property=apple")
  @WithResource(name = "config/2-second/testproperties.properties", content = "second.property=ball")
  @WithResource(name = "config/..hidden/testproperties.properties", content = "fourth.property=shouldbehidden")
  @WithResource(name = "config/nested/3-third/testproperties.properties", content = "third.property=shouldnotbefound")
  void runWhenHasWildcardLocationLoadsFromAllMatchingLocations(@ResourcesRoot Path resourcesRoot) {
    ConfigurableApplicationContext context = this.application.run(
            "--app.config.location=file:" + resourcesRoot + "/config/*/", "--app.config.name=testproperties");
    ConfigurableEnvironment environment = context.getEnvironment();
    assertThat(environment.getProperty("first.property")).isEqualTo("apple");
    assertThat(environment.getProperty("second.property")).isEqualTo("ball");
    assertThat(environment.getProperty("third.property")).isNull();
    assertThat(environment.getProperty("fourth.property")).isNull();
  }

  @Test
  void runWhenOptionalWildcardLocationDoesNotExistDoesNotThrowException() {
    assertThatNoException().isThrownBy(() -> this.application.run(
            "--app.config.location=optional:file:src/test/resources/nonexistent/*/testproperties.properties"));
  }

  @Test
  void runWhenMandatoryWildcardLocationDoesNotExistThrowsException() {
    assertThatExceptionOfType(ConfigDataLocationNotFoundException.class).isThrownBy(() -> this.application
            .run("--app.config.location=file:src/test/resources/nonexistent/*/testproperties.properties"));
  }

  @Test
  @WithResourceDirectory("config/empty")
  void runWhenMandatoryWildcardLocationHasEmptyFileDirectory(@ResourcesRoot Path resourcesRoot) {
    assertThatNoException()
            .isThrownBy(() -> this.application.run("--app.config.location=file:" + resourcesRoot + "/config/*/"));
  }

  @Test
  @WithResourceDirectory("config/empty")
  void runWhenMandatoryWildcardLocationHasNoSubdirectories(@ResourcesRoot Path resourcesRoot) {
    String location = "file:" + resourcesRoot + "/config/empty/*/";
    assertThatExceptionOfType(ConfigDataLocationNotFoundException.class).isThrownBy(
                    () -> this.application.run("--app.config.location=" + location))
            .withMessage("Config data location '" + location + "' contains no subdirectories");
  }

  @Test
  void runWhenHasMandatoryWildcardLocationThatDoesNotExist() {
    assertThatExceptionOfType(ConfigDataLocationNotFoundException.class)
            .isThrownBy(() -> this.application.run("--app.config.location=file:invalid/*/"));
  }

  @Test
  void runWhenHasOptionalWildcardLocationThatDoesNotExistDoesNotThrow() {
    assertThatNoException()
            .isThrownBy(() -> this.application.run("--app.config.location=optional:file:invalid/*/"));
  }

  @Test
  @WithResourceDirectory("config/empty")
  void runWhenOptionalWildcardLocationHasNoSubdirectoriesDoesNotThrow(@ResourcesRoot Path resourcesRoot) {
    assertThatNoException().isThrownBy(() -> this.application
            .run("--app.config.location=optional:file:" + resourcesRoot + "/config/empty/*/"));
  }

  @Test
    // gh-24990
  @WithResource(name = "application-activate-on-profile-in-profile-specific-file.properties", content = """
      infra.profiles.active=test,other
      """)
  @WithResource(name = "application-activate-on-profile-in-profile-specific-file-test.properties", content = """
      test1=test1
      #---
      app.config.activate.on-profile=other
      test2=test2
      """)
  void runWhenHasProfileSpecificFileWithActiveOnProfileProperty() {
    ConfigurableApplicationContext context = this.application
            .run("--app.config.name=application-activate-on-profile-in-profile-specific-file");
    ConfigurableEnvironment environment = context.getEnvironment();
    assertThat(environment.getProperty("test1")).isEqualTo("test1");
    assertThat(environment.getProperty("test2")).isEqualTo("test2");
  }

  @Test
    // gh-26960
  @WithResource(name = "application-profile-specific-import-with-import.properties", content = """
      infra.profiles.active=p1,p2
      application-profile-specific-import-with-import=true
      """)
  @WithResource(name = "application-profile-specific-import-with-import-p1.properties", content = """
      application-profile-specific-import-with-import-p1=true
      app.config.import=application-profile-specific-import-with-import-import.properties
      """)
  @WithResource(name = "application-profile-specific-import-with-import-import.properties", content = """
      application-profile-specific-import-with-import-import=true
      """)
  @WithResource(name = "application-profile-specific-import-with-import-import-p1.properties", content = """
      application-profile-specific-import-with-import-import-p1=true
      """)
  @WithResource(name = "application-profile-specific-import-with-import-import-p2.properties", content = """
      application-profile-specific-import-with-import-import-p2=true
      """)
  void runWhenHasProfileSpecificImportWithImportImportsSecondProfileSpecificFile() {
    ConfigurableApplicationContext context = this.application
            .run("--app.config.name=application-profile-specific-import-with-import");
    ConfigurableEnvironment environment = context.getEnvironment();
    assertThat(environment.containsProperty("application-profile-specific-import-with-import")).isTrue();
    assertThat(environment.containsProperty("application-profile-specific-import-with-import-p1")).isTrue();
    assertThat(environment.containsProperty("application-profile-specific-import-with-import-p2")).isFalse();
    assertThat(environment.containsProperty("application-profile-specific-import-with-import-import")).isTrue();
    assertThat(environment.containsProperty("application-profile-specific-import-with-import-import-p1")).isTrue();
    assertThat(environment.containsProperty("application-profile-specific-import-with-import-import-p2")).isTrue();
  }

  @Test
  @WithResource(name = "application-profile-specific-import-with-custom-import.properties", content = """
      infra.profiles.active=p1,p2
      """)
  @WithResource(name = "application-profile-specific-import-with-custom-import-p1.properties", content = """
      app.config.import:test:boot
      """)
  void runWhenHasProfileSpecificImportWithCustomImportResolvesProfileSpecific() {
    ConfigurableApplicationContext context = this.application
            .run("--app.config.name=application-profile-specific-import-with-custom-import");
    ConfigurableEnvironment environment = context.getEnvironment();
    assertThat(environment.containsProperty("test:boot")).isTrue();
    assertThat(environment.containsProperty("test:boot:ps")).isTrue();
  }

  @Test
  @WithResource(name = "file-in-root-and-config-with-profile.properties", content = """
      file-in-root-and-config-with-profile=true
      v1=file-in-root-and-config-with-profile
      v2=file-in-root-and-config-with-profile
      """)
  @WithResource(name = "file-in-root-and-config-with-profile-p1.properties", content = """
      file-in-root-and-config-with-profile-p1=true
      v1=file-in-root-and-config-with-profile-p1
      v2=file-in-root-and-config-with-profile-p1
      """)
  @WithResource(name = "file-in-root-and-config-with-profile-p2.properties", content = """
      file-in-root-and-config-with-profile-p2=true
      v1=file-in-root-and-config-with-profile-p2
      v2=file-in-root-and-config-with-profile-p2
      """)
  @WithResource(name = "config/file-in-root-and-config-with-profile.properties", content = """
      config-file-in-root-and-config-with-profile=true
      v1=config-file-in-root-and-config-with-profile
      v2=config-file-in-root-and-config-with-profile
      """)
  @WithResource(name = "config/file-in-root-and-config-with-profile-p1.properties", content = """
      config-file-in-root-and-config-with-profile-p1=true
      v1=config-file-in-root-and-config-with-profile-p1
      #v2 intentionally missing
      """)
  @WithResource(name = "config/file-in-root-and-config-with-profile-p2.properties", content = """
      config-file-in-root-and-config-with-profile-p2=true
      v1=config-file-in-root-and-config-with-profile-p2
      #v2 intentionally missing
      """)
  void runWhenHasFilesInRootAndConfigWithProfiles() {
    ConfigurableApplicationContext context = this.application
            .run("--app.config.name=file-in-root-and-config-with-profile", "--infra.profiles.active=p1,p2");
    ConfigurableEnvironment environment = context.getEnvironment();
    assertThat(environment.containsProperty("file-in-root-and-config-with-profile")).isTrue();
    assertThat(environment.containsProperty("file-in-root-and-config-with-profile-p1")).isTrue();
    assertThat(environment.containsProperty("file-in-root-and-config-with-profile-p2")).isTrue();
    assertThat(environment.containsProperty("config-file-in-root-and-config-with-profile")).isTrue();
    assertThat(environment.containsProperty("config-file-in-root-and-config-with-profile-p1")).isTrue();
    assertThat(environment.containsProperty("config-file-in-root-and-config-with-profile-p2")).isTrue();
    assertThat(environment.getProperty("v1")).isEqualTo("config-file-in-root-and-config-with-profile-p2");
    assertThat(environment.getProperty("v2")).isEqualTo("file-in-root-and-config-with-profile-p2");
  }

  @Test
  void runWhenProfileActivatedViaSystemEnvironmentVariableWithPrefix() {
    this.application.setEnvironmentPrefix("example.prefix");
    this.application.setEnvironment(new TestApplicationEnvironment() {

      @Override
      public Map<String, Object> getSystemEnvironment() {
        return Map.of("EXAMPLE_PREFIX_INFRA_PROFILES_ACTIVE", "other,dev");
      }

    });
    ConfigurableApplicationContext context = this.application.run();
    assertThat(context.getEnvironment().getActiveProfiles()).contains("dev", "other");
  }

  @Test
  @WithResource(name = "application.properties", content = """
          infra.profiles.active=fa!l
          """)
  void invalidProfileActivePropertyThrowsException() {
    assertThatExceptionOfType(BindException.class).isThrownBy(() -> this.application.run())
            .havingCause()
            .withMessageContaining("must contain a letter");
  }

  @Test
  @WithResource(name = "application.properties", content = """
          infra.profiles.include=fa!l
          """)
  void invalidProfileIncludePropertyThrowsException() {
    assertThatExceptionOfType(BindException.class).isThrownBy(() -> this.application.run())
            .havingCause()
            .withMessageContaining("must contain a letter");
  }

  @Test
  @WithResource(name = "application.properties", content = """
          infra.profiles.active=p!1
          infra.profiles.include=p!2
          infra.profiles.validate=false
          """)
  void unvalidatedProfileProperties() {
    assertThatNoException().isThrownBy(() -> this.application.run());
  }

  private Condition<ConfigurableEnvironment> matchingPropertySource(final String sourceName) {
    return new Condition<>("environment containing property source " + sourceName) {

      @Override
      public boolean matches(ConfigurableEnvironment value) {
        value.getPropertySources().forEach((ps) -> System.out.println(ps.getName()));
        return value.getPropertySources().contains(sourceName);
      }

    };
  }

  private void assertProfileExpression(String value, String... activeProfiles) {
    this.application.setAdditionalProfiles(activeProfiles);
    ConfigurableApplicationContext context = this.application.run("--app.config.name=testprofileexpression",
            "--app.config.location=classpath:configdata/profiles/");
    String property = context.getEnvironment().getProperty("my.property");
    assertThat(property).isEqualTo(value);
  }

  @Configuration(proxyBeanMethods = false)
  static class Config {

  }

  static class LocationResolver implements ConfigDataLocationResolver<TestConfigDataResource> {

    @Override
    public boolean isResolvable(ConfigDataLocationResolverContext context, ConfigDataLocation location) {
      return location.hasPrefix("test:");

    }

    @Override
    public List<TestConfigDataResource> resolve(ConfigDataLocationResolverContext context,
            ConfigDataLocation location)
            throws ConfigDataLocationNotFoundException, ConfigDataResourceNotFoundException {
      return Collections.singletonList(new TestConfigDataResource(location, false));
    }

    @Override
    public List<TestConfigDataResource> resolveProfileSpecific(ConfigDataLocationResolverContext context,
            ConfigDataLocation location, infra.app.context.config.Profiles profiles)
            throws ConfigDataLocationNotFoundException {
      return Collections.singletonList(new TestConfigDataResource(location, true));
    }

  }

  static class Loader implements ConfigDataLoader<TestConfigDataResource> {

    @Override
    public ConfigData load(ConfigDataLoaderContext context, TestConfigDataResource resource)
            throws IOException, ConfigDataResourceNotFoundException {
      if (resource.isOptional()) {
        return null;
      }
      Map<String, Object> map = new LinkedHashMap<>();
      if (!resource.isProfileSpecific()) {
        map.put("infra", "boot");
      }
      String suffix = (!resource.isProfileSpecific()) ? "" : ":ps";
      map.put(resource.toString() + suffix, "true");
      MapPropertySource propertySource = new MapPropertySource("loaded" + suffix, map);
      return new ConfigData(Collections.singleton(propertySource));
    }

  }

  static class TestConfigDataResource extends ConfigDataResource {

    private final ConfigDataLocation location;

    private boolean profileSpecific;

    TestConfigDataResource(ConfigDataLocation location, boolean profileSpecific) {
      super(location.toString().contains("optionalresult"));
      this.location = location;
      this.profileSpecific = profileSpecific;
    }

    boolean isProfileSpecific() {
      return this.profileSpecific;
    }

    @Override
    public boolean equals(Object obj) {
      if (this == obj) {
        return true;
      }
      if (obj == null || getClass() != obj.getClass()) {
        return false;
      }
      TestConfigDataResource other = (TestConfigDataResource) obj;
      return ObjectUtils.nullSafeEquals(this.location, other.location)
              && this.profileSpecific == other.profileSpecific;
    }

    @Override
    public int hashCode() {
      return 0;
    }

    @Override
    public String toString() {
      return this.location.toString();
    }

  }

}
