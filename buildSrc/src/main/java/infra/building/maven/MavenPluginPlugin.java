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

package infra.building.maven;

import org.gradle.api.DefaultTask;
import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.Task;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.CopySpec;
import org.gradle.api.file.Directory;
import org.gradle.api.plugins.JavaLibraryPlugin;
import org.gradle.api.plugins.JavaPlugin;
import org.gradle.api.plugins.JavaPluginExtension;
import org.gradle.api.provider.Provider;
import org.gradle.api.publish.PublishingExtension;
import org.gradle.api.publish.maven.MavenPublication;
import org.gradle.api.publish.maven.plugins.MavenPublishPlugin;
import org.gradle.api.tasks.OutputDirectory;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.SourceSet;
import org.gradle.api.tasks.SourceSetContainer;
import org.gradle.api.tasks.Sync;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.TaskExecutionException;
import org.gradle.api.tasks.TaskProvider;
import org.gradle.api.tasks.bundling.Jar;
import org.gradle.api.tasks.javadoc.Javadoc;
import org.gradle.external.javadoc.StandardJavadocDocletOptions;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import infra.building.test.IntegrationTestPlugin;
import io.spring.javaformat.formatter.FileEdit;
import io.spring.javaformat.formatter.FileFormatter;

/**
 * Plugin for building Infra Maven Plugin.
 *
 * @author Andy Wilkinson
 * @author Phillip Webb
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class MavenPluginPlugin implements Plugin<Project> {

  @Override
  public void apply(Project project) {
    project.getPlugins().apply(JavaLibraryPlugin.class);
    project.getPlugins().apply(MavenPublishPlugin.class);
    project.getPlugins().apply(IntegrationTestPlugin.class);

    TaskProvider<Jar> jarTask = project.getTasks().named(JavaPlugin.JAR_TASK_NAME, Jar.class);
    configurePomPackaging(project);
    TaskProvider<MavenExec> generateHelpMojoTask = addGenerateHelpMojoTask(project, jarTask);
    TaskProvider<MavenExec> generatePluginDescriptorTask = addGeneratePluginDescriptorTask(
            project, jarTask, generateHelpMojoTask);
    addDocumentPluginGoalsTask(project, generatePluginDescriptorTask);
  }

  private void configurePomPackaging(Project project) {
    PublishingExtension publishing = project.getExtensions().getByType(PublishingExtension.class);
    publishing.getPublications().withType(MavenPublication.class, this::setPackaging);
  }

  private void setPackaging(MavenPublication mavenPublication) {
    mavenPublication.pom(pom -> pom.setPackaging("maven-plugin"));
  }

  private void addDocumentPluginGoalsTask(Project project, TaskProvider<MavenExec> generatePluginDescriptorTask) {
    project.getTasks().register("documentPluginGoals", DocumentPluginGoals.class, task -> {
      File pluginXml = new File(generatePluginDescriptorTask.get().getOutputs().getFiles().getSingleFile(), "plugin.xml");
      task.setPluginXml(pluginXml);
      task.setOutputDir(project.getLayout().getBuildDirectory().dir("docs/generated/goals").get().getAsFile());
      task.dependsOn(generatePluginDescriptorTask);
    });
  }

  private TaskProvider<MavenExec> addGenerateHelpMojoTask(Project project, TaskProvider<Jar> jarTask) {
    Provider<Directory> helpMojoDir = project.getLayout().getBuildDirectory().dir("help-mojo");
    TaskProvider<Sync> syncHelpMojoInputs = createSyncHelpMojoInputsTask(project, helpMojoDir);
    TaskProvider<MavenExec> generateHelpMojo = project.getTasks().register("generateHelpMojo", MavenExec.class, task -> {
      task.setProjectDir(helpMojoDir.get().getAsFile());
      task.args("org.apache.maven.plugins:maven-plugin-plugin:3.6.1:helpmojo");
      task.getOutputs().dir(helpMojoDir.map(dir -> dir.dir("target/generated-sources/plugin")));
      task.dependsOn(syncHelpMojoInputs);
    });
    jarTask.configure(jar -> jar.from(generateHelpMojo).exclude("**/*.java"));
    return generateHelpMojo;
  }

  private TaskProvider<Sync> createSyncHelpMojoInputsTask(Project project, Provider<Directory> helpMojoDir) {
    File pomFile = new File(project.getProjectDir(), "src/maven/resources/pom.xml");
    return project.getTasks().register("syncHelpMojoInputs", Sync.class, task -> {
      task.into(helpMojoDir);
      task.from(pomFile, copy -> replaceVersionPlaceholder(copy, project.getVersion().toString()));
    });
  }

  private TaskProvider<MavenExec> addGeneratePluginDescriptorTask(Project project, TaskProvider<Jar> jarTask,
          TaskProvider<MavenExec> generateHelpMojoTask) {
    Provider<Directory> pluginDescriptorDir = project.getLayout().getBuildDirectory().dir("plugin-descriptor");
    Provider<Directory> generatedHelpMojoDir = project.getLayout().getBuildDirectory().dir("generated/sources/helpMojo");
    SourceSet mainSourceSet = getMainSourceSet(project);
    project.getTasks().withType(Javadoc.class).configureEach(this::setJavadocOptions);

    TaskProvider<FormatHelpMojoSource> formattedHelpMojoSource = createFormatHelpMojoSource(project,
            generateHelpMojoTask, generatedHelpMojoDir);

    mainSourceSet.java(javaSources -> javaSources.srcDir(formattedHelpMojoSource));
    TaskProvider<Sync> pluginDescriptorInputs = createSyncPluginDescriptorInputs(project, pluginDescriptorDir, mainSourceSet);
    TaskProvider<MavenExec> generatePluginDescriptor = createGeneratePluginDescriptorTask(project, pluginDescriptorDir,
            pluginDescriptorInputs);
    jarTask.configure(jar -> jar.from(generatePluginDescriptor, copy -> copy.into("META-INF/maven/")));
    return generatePluginDescriptor;
  }

  private SourceSet getMainSourceSet(Project project) {
    SourceSetContainer sourceSets = project.getExtensions().getByType(JavaPluginExtension.class).getSourceSets();
    return sourceSets.getByName(SourceSet.MAIN_SOURCE_SET_NAME);
  }

  private void setJavadocOptions(Javadoc javadoc) {
    StandardJavadocDocletOptions options = (StandardJavadocDocletOptions) javadoc.getOptions();
    options.addMultilineStringsOption("tag").setValue(Arrays.asList("goal:X", "requiresProject:X", "threadSafe:X"));
  }

  private TaskProvider<FormatHelpMojoSource> createFormatHelpMojoSource(Project project,
          TaskProvider<MavenExec> generateHelpMojoTask, Provider<Directory> generatedHelpMojoDir) {
    return project.getTasks().register("formatHelpMojoSource", FormatHelpMojoSource.class, task -> {
      task.setGenerator(generateHelpMojoTask);
      task.setOutputDir(generatedHelpMojoDir.get().getAsFile());
    });
  }

  private TaskProvider<Sync> createSyncPluginDescriptorInputs(Project project, Provider<Directory> destination,
          SourceSet sourceSet) {
    File pomFile = new File(project.getProjectDir(), "src/maven/resources/pom.xml");
    return project.getTasks().register("syncPluginDescriptorInputs", Sync.class, task -> {
      task.into(destination);
      task.from(pomFile, copy -> replaceVersionPlaceholder(copy, project.getVersion().toString()));
      task.from(sourceSet.getOutput().getClassesDirs(), copy -> copy.into("target/classes"));
      task.from(sourceSet.getAllJava().getSourceDirectories(), copy -> copy.into("src/main/java"));
      task.getInputs().property("version", project.getVersion());
      task.dependsOn(sourceSet.getClassesTaskName());
    });
  }

  private TaskProvider<MavenExec> createGeneratePluginDescriptorTask(Project project, Provider<Directory> mavenDir,
          TaskProvider<Sync> pluginDescriptorInputs) {
    return project.getTasks().register("generatePluginDescriptor", MavenExec.class, task -> {
      task.args("org.apache.maven.plugins:maven-plugin-plugin:3.6.1:descriptor");
      task.getOutputs().dir(mavenDir.map(dir -> dir.dir("target/classes/META-INF/maven")));
      task.getInputs().dir(mavenDir.map(dir -> dir.dir("target/classes/infra")))
              .withPathSensitivity(PathSensitivity.RELATIVE)
              .withPropertyName("plugin classes");
      task.setProjectDir(mavenDir.get().getAsFile());
      task.dependsOn(pluginDescriptorInputs);
    });
  }

  private void replaceVersionPlaceholder(CopySpec copy, String version) {
    copy.filter(input -> replaceVersionPlaceholder(version, input));
  }

  private String replaceVersionPlaceholder(String version, String input) {
    return input.replace("{{version}}", version);
  }

  public static class FormatHelpMojoSource extends DefaultTask {

    private final ConfigurableFileCollection generatedSource = getProject().files();

    private File outputDir;

    void setGenerator(TaskProvider<? extends Task> generator) {
      this.generatedSource.from(generator);
      getInputs().files(this.generatedSource)
              .withPathSensitivity(PathSensitivity.RELATIVE)
              .withPropertyName("generated source");
    }

    @OutputDirectory
    public File getOutputDir() {
      return this.outputDir;
    }

    void setOutputDir(File outputDir) {
      this.outputDir = outputDir;
    }

    @TaskAction
    void syncAndFormat() {
      FileFormatter formatter = new FileFormatter();
      Path generatedSourceDir = this.generatedSource.getSingleFile().toPath();
      formatter.formatFiles(this.generatedSource.getAsFileTree(), StandardCharsets.UTF_8)
              .forEach(edit -> save(edit, generatedSourceDir));
    }

    private void save(FileEdit edit, Path generatedSourceDir) {
      Path relativePath = generatedSourceDir.relativize(edit.getFile().toPath());
      Path outputLocation = this.outputDir.toPath().resolve(relativePath);
      try {
        Files.createDirectories(outputLocation.getParent());
        Files.writeString(outputLocation, edit.getFormattedContent());
      }
      catch (Exception ex) {
        throw new TaskExecutionException(this, ex);
      }
    }

  }

}
