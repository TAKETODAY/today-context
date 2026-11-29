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

package infra.http.converter;

import org.apache.commons.fileupload2.core.AbstractFileUpload;
import org.apache.commons.fileupload2.core.AbstractRequestContext;
import org.apache.commons.fileupload2.core.DiskFileItem;
import org.apache.commons.fileupload2.core.DiskFileItemFactory;
import org.apache.commons.fileupload2.core.FileItem;
import org.apache.commons.fileupload2.core.FileItemFactory;
import org.apache.commons.fileupload2.core.FileItemInputIterator;
import org.apache.commons.fileupload2.core.FileUploadException;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.xml.transform.Source;
import javax.xml.transform.stream.StreamSource;

import infra.core.io.ClassPathResource;
import infra.core.ResolvableType;
import infra.core.io.Resource;
import infra.http.HttpEntity;
import infra.http.HttpHeaders;
import infra.http.MediaType;
import infra.http.MockHttpInputMessage;
import infra.http.MockHttpOutputMessage;
import infra.http.StreamingHttpOutputMessage;
import infra.http.converter.xml.SourceHttpMessageConverter;
import infra.util.DataSize;
import infra.util.LinkedMultiValueMap;
import infra.util.MultiValueMap;

import static infra.http.MediaType.APPLICATION_FORM_URLENCODED;
import static infra.http.MediaType.APPLICATION_JSON;
import static infra.http.MediaType.MULTIPART_FORM_DATA;
import static infra.http.MediaType.MULTIPART_MIXED;
import static infra.http.MediaType.MULTIPART_RELATED;
import static infra.http.MediaType.TEXT_XML;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link FormHttpMessageConverter} and
 * {@link AllEncompassingFormHttpMessageConverter}.
 *
 * @author Arjen Poutsma
 * @author Rossen Stoyanchev
 * @author Sam Brannen
 */
class FormHttpMessageConverterTests {

  private final FormHttpMessageConverter converter = new AllEncompassingFormHttpMessageConverter();

  @Test
  public void canRead() {
    assertCanRead(MultiValueMap.class, null);
    assertCanRead(APPLICATION_FORM_URLENCODED);

    assertCannotRead(String.class, null);
    assertCannotRead(String.class, APPLICATION_FORM_URLENCODED);
  }

  @Test
  public void cannotReadMultipart() {
    // Without custom multipart types supported
    asssertCannotReadMultipart();

    // Should still be the case with custom multipart types supported
    asssertCannotReadMultipart();
  }

  @Test
  public void canWrite() {
    assertCanWrite(APPLICATION_FORM_URLENCODED);
    assertCanWrite(MULTIPART_FORM_DATA);
    assertCanWrite(MULTIPART_MIXED);
    assertCanWrite(MULTIPART_RELATED);
    assertCanWrite(new MediaType("multipart", "form-data", StandardCharsets.UTF_8));
    assertCanWrite(MediaType.ALL);
    assertCanWrite(null);
  }

  @Test
  public void setSupportedMediaTypes() {
    this.converter.setSupportedMediaTypes(List.of(MULTIPART_FORM_DATA));
    assertCannotWrite(MULTIPART_MIXED);

    this.converter.setSupportedMediaTypes(List.of(MULTIPART_MIXED));
    assertCanWrite(MULTIPART_MIXED);
  }

  @Test
  public void addSupportedMediaTypes() {
    this.converter.setSupportedMediaTypes(List.of(MULTIPART_FORM_DATA));
    assertCannotWrite(MULTIPART_MIXED);

    this.converter.addSupportedMediaTypes(MULTIPART_RELATED);
    assertCanWrite(MULTIPART_RELATED);
  }

  @Test
  @SuppressWarnings("unchecked")
  public void readForm() throws Exception {
    String body = "name+1=value+1&name+2=value+2%2B1&name+2=value+2%2B2&name+3";
    MockHttpInputMessage inputMessage = new MockHttpInputMessage(body.getBytes(StandardCharsets.ISO_8859_1));
    inputMessage.getHeaders().setContentType(
            new MediaType("application", "x-www-form-urlencoded", StandardCharsets.ISO_8859_1));
    MultiValueMap<String, String> result = (MultiValueMap<String, String>) this.converter.read(MultiValueMap.class, inputMessage);

    assertThat(result.size()).as("Invalid result").isEqualTo(3);
    assertThat(result.getFirst("name 1")).as("Invalid result").isEqualTo("value 1");
    List<String> values = result.get("name 2");
    assertThat(values.size()).as("Invalid result").isEqualTo(2);
    assertThat(values.get(0)).as("Invalid result").isEqualTo("value 2+1");
    assertThat(values.get(1)).as("Invalid result").isEqualTo("value 2+2");
    assertThat(result.getFirst("name 3")).as("Invalid result").isNull();
  }

  @Test
  public void writeForm() throws IOException {
    MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
    body.setOrRemove("name 1", "value 1");
    body.add("name 2", "value 2+1");
    body.add("name 2", "value 2+2");
    body.add("name 3", null);
    MockHttpOutputMessage outputMessage = new MockHttpOutputMessage();
    this.converter.write(body, APPLICATION_FORM_URLENCODED, outputMessage);

    assertThat(outputMessage.getBodyAsString(UTF_8))
            .as("Invalid result").isEqualTo("name+1=value+1&name+2=value+2%2B1&name+2=value+2%2B2&name+3");
    assertThat(outputMessage.getHeaders().getContentType())
            .as("Invalid content-type").isEqualTo(APPLICATION_FORM_URLENCODED);
    assertThat(outputMessage.getHeaders().getContentLength())
            .as("Invalid content-length").isEqualTo(outputMessage.getBodyAsBytes().length);
  }

  @Test
  void canReadToMapTypes() {
    for (Class<?> type : List.of(Map.class, MultiValueMap.class, LinkedMultiValueMap.class)) {
      assertThat(converter.canRead(type, APPLICATION_FORM_URLENCODED)).isTrue();
      assertThat(converter.canRead(ResolvableType.forClass(type), APPLICATION_FORM_URLENCODED)).isTrue();
      assertThat(converter.canRead(ResolvableType.forClassWithGenerics(type, String.class, String.class),
              APPLICATION_FORM_URLENCODED)).isTrue();
    }
  }

  @Test
  void canWriteMapTypes() {
    for (Class<?> type : List.of(Map.class, MultiValueMap.class, LinkedMultiValueMap.class)) {
      assertThat(converter.canWrite(type, APPLICATION_FORM_URLENCODED)).isTrue();
      assertThat(converter.canWrite(ResolvableType.forClassWithGenerics(type, String.class, String.class),
              type, APPLICATION_FORM_URLENCODED)).isTrue();
    }
    assertThat(converter.canWrite(Map.class, MULTIPART_FORM_DATA)).isFalse();
  }

  @Test
  void legacyMediaTypeDefaultsRemainSupported() {
    for (Class<?> type : List.of(MultiValueMap.class, LinkedMultiValueMap.class)) {
      assertThat(converter.canRead(type, null)).isTrue();
      assertThat(converter.canWrite(type, null)).isTrue();
      assertThat(converter.canWrite(type, MediaType.ALL)).isTrue();
      assertThat(converter.canRead(type, MULTIPART_FORM_DATA)).isFalse();
    }
  }

  @Test
  void plainMapRequiresFormMediaType() {
    for (MediaType mediaType : new MediaType[] { null, MediaType.ALL, new MediaType("application", "*"), APPLICATION_JSON }) {
      assertThat(converter.canRead(Map.class, mediaType)).isFalse();
      assertThat(converter.canRead(ResolvableType.forClass(Map.class), mediaType)).isFalse();
      assertThat(converter.canWrite(Map.class, mediaType)).isFalse();
      assertThat(converter.canWrite(ResolvableType.forClass(Map.class), Map.class, mediaType)).isFalse();
    }
  }

  @Test
  void readFormAsMapKeepsOnlyFirstValueIncludingNull() throws Exception {
    MockHttpInputMessage message = new MockHttpInputMessage("name=first&name=second&empty&empty=later".getBytes(UTF_8));
    message.getHeaders().setContentType(APPLICATION_FORM_URLENCODED);
    Map<String, ?> result = converter.read(ResolvableType.forClassWithGenerics(Map.class, String.class, String.class), message, null);
    assertThat(result).hasSize(2);
    assertThat(result.get("name")).isEqualTo("first");
    assertThat(result).containsKey("empty");
    assertThat(result.get("empty")).isNull();
  }

  @Test
  void readFormAsMap() throws Exception {
    String body = "name+1=value+1&name+2=value+2&name+3";
    MockHttpInputMessage inputMessage = new MockHttpInputMessage(body.getBytes(StandardCharsets.ISO_8859_1));
    inputMessage.getHeaders().setContentType(
            new MediaType("application", "x-www-form-urlencoded", StandardCharsets.ISO_8859_1));
    Map<String, ?> result = converter.read(ResolvableType.forClass(Map.class), inputMessage, null);
    assertThat(result).hasSize(3);
    assertThat(result.get("name 1")).isEqualTo("value 1");
    assertThat(result.get("name 2")).isEqualTo("value 2");
    assertThat(result.get("name 3")).isNull();
  }

  @Test
  void writeFormFromMap() throws IOException {
    Map<String, String> body = new HashMap<>();
    body.put("name 1", "value 1");
    body.put("name 2", "value 2");
    MockHttpOutputMessage outputMessage = new MockHttpOutputMessage();
    converter.write(body, APPLICATION_FORM_URLENCODED, outputMessage);
    assertThat(outputMessage.getBodyAsString(UTF_8)).isEqualTo("name+2=value+2&name+1=value+1");
    assertThat(outputMessage.getHeaders().getContentType()).isEqualTo(APPLICATION_FORM_URLENCODED);
    assertThat(outputMessage.getHeaders().getContentLength()).isEqualTo(outputMessage.getBodyAsBytes().length);
  }

  @Test
  void writeFormFromMultiValueMapWithNonStringValues() throws IOException {
    MultiValueMap<String, Object> body = MultiValueMap.forLinkedHashMap();
    body.add("string", "value 1");
    body.add("int", 1);
    body.add("long", 10L);
    body.add("boolean", true);
    body.add("null", null);
    MockHttpOutputMessage outputMessage = new MockHttpOutputMessage();
    this.converter.write(body, MediaType.APPLICATION_FORM_URLENCODED, outputMessage);

    assertThat(outputMessage.getBodyAsString(UTF_8))
            .isEqualTo("string=value+1&int=1&long=10&boolean=true&null");
    assertThat(outputMessage.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_FORM_URLENCODED);
  }

  @Test
  void writeFormFromMapWithNonStringValues() throws IOException {
    LinkedHashMap<String, Object> body = new LinkedHashMap<>();
    body.put("string", "value 1");
    body.put("int", 1);
    body.put("boolean", true);
    MockHttpOutputMessage outputMessage = new MockHttpOutputMessage();
    this.converter.write(body, MediaType.APPLICATION_FORM_URLENCODED, outputMessage);

    assertThat(outputMessage.getBodyAsString(UTF_8))
            .isEqualTo("string=value+1&int=1&boolean=true");
  }

  @Test
  public void writeMultipart() throws Exception {

    MultiValueMap<String, Object> parts = new LinkedMultiValueMap<>();
    parts.add("name 1", "value 1");
    parts.add("name 2", "value 2+1");
    parts.add("name 2", "value 2+2");
    parts.add("name 3", null);

    Resource logo = new ClassPathResource("/infra/http/converter/logo.jpg");
    assertThat(logo.contentLength()).isPositive();
    parts.add("logo", logo);

    Resource utf8 = new ClassPathResource("/infra/http/converter/logo.jpg") {
      @Override
      public String getName() {
        return "Hall\u00F6le.jpg";
      }
    };
    parts.add("utf8", utf8);

    MyBean myBean = new MyBean();
    myBean.setString("foo");
    HttpHeaders entityHeaders = HttpHeaders.forWritable();
    entityHeaders.setContentType(APPLICATION_JSON);
    HttpEntity<MyBean> entity = new HttpEntity<>(myBean, entityHeaders);
    parts.add("json", entity);

    Map<String, String> parameters = new LinkedHashMap<>(2);
    parameters.put("charset", StandardCharsets.UTF_8.name());
    parameters.put("foo", "bar");

    StreamingMockHttpOutputMessage outputMessage = new StreamingMockHttpOutputMessage();
    this.converter.write(parts, new MediaType("multipart", "form-data", parameters), outputMessage);

    final MediaType contentType = outputMessage.getHeaders().getContentType();
    assertThat(contentType.getParameters()).containsKeys("charset", "boundary", "foo"); // gh-21568, gh-25839

    MockFileUpload<DiskFileItem, DiskFileItemFactory> fileUpload = new MockFileUpload<>(DiskFileItemFactory.builder()
            .setCharset(StandardCharsets.UTF_8)
            .setThreshold(DataSize.ofMegabytes(10).toBytesInt())
            .get());

    List<DiskFileItem> items = fileUpload.parseRequest(new MockContext(outputMessage));

    assertThat(items).hasSize(6);
    FileItem item = items.get(0);
    assertThat(item.isFormField()).isTrue();
    assertThat(item.getFieldName()).isEqualTo("name 1");
    assertThat(item.getString()).isEqualTo("value 1");

    item = items.get(1);
    assertThat(item.isFormField()).isTrue();
    assertThat(item.getFieldName()).isEqualTo("name 2");
    assertThat(item.getString()).isEqualTo("value 2+1");

    item = items.get(2);
    assertThat(item.isFormField()).isTrue();
    assertThat(item.getFieldName()).isEqualTo("name 2");
    assertThat(item.getString()).isEqualTo("value 2+2");

    item = items.get(3);
    assertThat(item.isFormField()).isFalse();
    assertThat(item.getFieldName()).isEqualTo("logo");
    assertThat(item.getName()).isEqualTo("logo.jpg");
    assertThat(item.getContentType()).isEqualTo("image/jpeg");
    assertThat(item.getSize()).isEqualTo(logo.getFile().length());

    item = items.get(4);
    assertThat(item.isFormField()).isFalse();
    assertThat(item.getFieldName()).isEqualTo("utf8");
    assertThat(item.getName()).isEqualTo("Hall\u00F6le.jpg");
    assertThat(item.getContentType()).isEqualTo("image/jpeg");
    assertThat(item.getSize()).isEqualTo(logo.getFile().length());

    item = items.get(5);
    assertThat(item.getFieldName()).isEqualTo("json");
    assertThat(item.getContentType()).isEqualTo("application/json");
  }

  @Test
  public void writeMultipartWithSourceHttpMessageConverter() throws Exception {

    converter.setPartConverters(List.of(
            new StringHttpMessageConverter(),
            new ResourceHttpMessageConverter(),
            new SourceHttpMessageConverter<>()));

    MultiValueMap<String, Object> parts = new LinkedMultiValueMap<>();
    parts.add("name 1", "value 1");
    parts.add("name 2", "value 2+1");
    parts.add("name 2", "value 2+2");
    parts.add("name 3", null);

    Resource logo = new ClassPathResource("/infra/http/converter/logo.jpg");
    assertThat(logo.contentLength()).isPositive();
    parts.add("logo", logo);

    Resource utf8 = new ClassPathResource("/infra/http/converter/logo.jpg") {
      @Override
      public String getName() {
        return "Hall\u00F6le.jpg";
      }
    };
    parts.add("utf8", utf8);

    Source xml = new StreamSource(new StringReader("<root><child/></root>"));
    HttpHeaders entityHeaders = HttpHeaders.forWritable();
    entityHeaders.setContentType(TEXT_XML);
    HttpEntity<Source> entity = new HttpEntity<>(xml, entityHeaders);
    parts.add("xml", entity);

    Map<String, String> parameters = new LinkedHashMap<>(2);
    parameters.put("charset", StandardCharsets.UTF_8.name());
    parameters.put("foo", "bar");

    StreamingMockHttpOutputMessage outputMessage = new StreamingMockHttpOutputMessage();
    this.converter.write(parts,
            new MediaType("multipart", "form-data", parameters), outputMessage);

    final MediaType contentType = outputMessage.getHeaders().getContentType();
    assertThat(contentType.getParameters()).containsKeys("charset", "boundary", "foo");

    MockFileUpload<DiskFileItem, DiskFileItemFactory> fileUpload = new MockFileUpload<>(DiskFileItemFactory.builder()
            .setCharset(StandardCharsets.UTF_8)
            .setThreshold(DataSize.ofMegabytes(10).toBytesInt())
            .get());

    List<DiskFileItem> items = fileUpload.parseRequest(new MockContext(outputMessage));

    assertThat(items).hasSize(6);
    FileItem item = items.get(0);
    assertThat(item.isFormField()).isTrue();
    assertThat(item.getFieldName()).isEqualTo("name 1");
    assertThat(item.getString()).isEqualTo("value 1");

    item = items.get(1);
    assertThat(item.isFormField()).isTrue();
    assertThat(item.getFieldName()).isEqualTo("name 2");
    assertThat(item.getString()).isEqualTo("value 2+1");

    item = items.get(2);
    assertThat(item.isFormField()).isTrue();
    assertThat(item.getFieldName()).isEqualTo("name 2");
    assertThat(item.getString()).isEqualTo("value 2+2");

    item = items.get(3);
    assertThat(item.isFormField()).isFalse();
    assertThat(item.getFieldName()).isEqualTo("logo");
    assertThat(item.getName()).isEqualTo("logo.jpg");
    assertThat(item.getContentType()).isEqualTo("image/jpeg");
    assertThat(item.getSize()).isEqualTo(logo.getFile().length());

    item = items.get(4);
    assertThat(item.isFormField()).isFalse();
    assertThat(item.getFieldName()).isEqualTo("utf8");
    assertThat(item.getName()).isEqualTo("Hall\u00F6le.jpg");
    assertThat(item.getContentType()).isEqualTo("image/jpeg");
    assertThat(item.getSize()).isEqualTo(logo.getFile().length());

    item = items.get(5);
    assertThat(item.getFieldName()).isEqualTo("xml");
    assertThat(item.getContentType()).isEqualTo("text/xml");
  }

  @Test
  public void writeMultipartOrder() throws Exception {
    MyBean myBean = new MyBean();
    myBean.setString("foo");

    MultiValueMap<String, Object> parts = new LinkedMultiValueMap<>();
    parts.add("part1", myBean);

    HttpHeaders entityHeaders = HttpHeaders.forWritable();
    entityHeaders.setContentType(TEXT_XML);
    HttpEntity<MyBean> entity = new HttpEntity<>(myBean, entityHeaders);
    parts.add("part2", entity);

    MockHttpOutputMessage outputMessage = new MockHttpOutputMessage();
    this.converter.setMultipartCharset(StandardCharsets.UTF_8);
    this.converter.write(parts, new MediaType("multipart", "form-data", StandardCharsets.UTF_8), outputMessage);

    final MediaType contentType = outputMessage.getHeaders().getContentType();
    assertThat(contentType.getParameter("boundary")).as("No boundary found").isNotNull();

    MockFileUpload<DiskFileItem, DiskFileItemFactory> fileUpload = new MockFileUpload<>(DiskFileItemFactory.builder()
            .setCharset(StandardCharsets.UTF_8)
            .setThreshold(DataSize.ofMegabytes(10).toBytesInt())
            .get());

    List<DiskFileItem> items = fileUpload.parseRequest(new MockContext(outputMessage));

    assertThat(items).hasSize(2);

    FileItem item = items.get(0);
    assertThat(item.isFormField()).isTrue();
    assertThat(item.getFieldName()).isEqualTo("part1");
    assertThat(item.getString()).isEqualTo("{\"string\":\"foo\"}");

    item = items.get(1);
    assertThat(item.isFormField()).isTrue();
    assertThat(item.getFieldName()).isEqualTo("part2");

    // With developer builds we get: <MyBean><string>foo</string></MyBean>
    // But on CI server we get: <MyBean xmlns=""><string>foo</string></MyBean>
    // So... we make a compromise:
    assertThat(item.getString())
            .startsWith("<MyBean")
            .endsWith("><string>foo</string></MyBean>");
  }

  @Test
  public void writeMultipartCharset() throws Exception {
    MultiValueMap<String, Object> parts = new LinkedMultiValueMap<>();
    Resource logo = new ClassPathResource("/infra/http/converter/logo.jpg");
    parts.add("logo", logo);

    MockHttpOutputMessage outputMessage = new MockHttpOutputMessage();
    this.converter.write(parts, MULTIPART_FORM_DATA, outputMessage);

    MediaType contentType = outputMessage.getHeaders().getContentType();
    Map<String, String> parameters = contentType.getParameters();
    assertThat(parameters).containsOnlyKeys("boundary");

    this.converter.setCharset(StandardCharsets.ISO_8859_1);

    outputMessage = new MockHttpOutputMessage();
    this.converter.write(parts, MULTIPART_FORM_DATA, outputMessage);

    parameters = outputMessage.getHeaders().getContentType().getParameters();
    assertThat(parameters).containsOnlyKeys("boundary", "charset");
    assertThat(parameters).containsEntry("charset", "ISO-8859-1");
  }

  @Test
  void readInvalidFormWithValueThatWontUrlDecode() {
    //java.net.URLDecoder doesn't like negative integer values after a % character
    String body = "name+1=value+1&name+2=value+2%" + ((char) -1);
    assertInvalidFormIsRejectedWithSpecificException(body);
  }

  @Test
  void readInvalidFormWithNameThatWontUrlDecode() {
    //java.net.URLDecoder doesn't like negative integer values after a % character
    String body = "name+1=value+1&name+2%" + ((char) -1) + "=value+2";
    assertInvalidFormIsRejectedWithSpecificException(body);
  }

  @Test
  void readInvalidFormWithNameWithNoValueThatWontUrlDecode() {
    //java.net.URLDecoder doesn't like negative integer values after a % character
    String body = "name+1=value+1&name+2%" + ((char) -1);
    assertInvalidFormIsRejectedWithSpecificException(body);
  }

  private void assertInvalidFormIsRejectedWithSpecificException(String body) {
    MockHttpInputMessage inputMessage = new MockHttpInputMessage(body.getBytes(StandardCharsets.ISO_8859_1));
    inputMessage.getHeaders().setContentType(
            new MediaType("application", "x-www-form-urlencoded", StandardCharsets.ISO_8859_1));

    assertThatThrownBy(() -> this.converter.read(null, inputMessage))
            .isInstanceOf(HttpMessageNotReadableException.class)
            .hasCauseInstanceOf(IllegalArgumentException.class)
            .hasMessage("Could not decode HTTP form payload");
  }

  private void assertCanRead(MediaType mediaType) {
    assertCanRead(MultiValueMap.class, mediaType);
  }

  private void assertCanRead(Class<?> clazz, MediaType mediaType) {
    assertThat(this.converter.canRead(clazz, mediaType)).as(clazz.getSimpleName() + " : " + mediaType).isTrue();
  }

  private void asssertCannotReadMultipart() {
    assertCannotRead(new MediaType("multipart", "*"));
    assertCannotRead(MULTIPART_FORM_DATA);
    assertCannotRead(MULTIPART_MIXED);
    assertCannotRead(MULTIPART_RELATED);
  }

  private void assertCannotRead(MediaType mediaType) {
    assertCannotRead(MultiValueMap.class, mediaType);
  }

  private void assertCannotRead(Class<?> clazz, MediaType mediaType) {
    assertThat(this.converter.canRead(clazz, mediaType)).as(clazz.getSimpleName() + " : " + mediaType).isFalse();
  }

  private void assertCanWrite(MediaType mediaType) {
    Class<?> clazz = MultiValueMap.class;
    assertThat(this.converter.canWrite(clazz, mediaType)).as(clazz.getSimpleName() + " : " + mediaType).isTrue();
  }

  private void assertCannotWrite(MediaType mediaType) {
    Class<?> clazz = MultiValueMap.class;
    assertThat(this.converter.canWrite(clazz, mediaType)).as(clazz.getSimpleName() + " : " + mediaType).isFalse();
  }

  private static class StreamingMockHttpOutputMessage extends MockHttpOutputMessage implements StreamingHttpOutputMessage {

    private boolean repeatable;

    public boolean wasRepeatable() {
      return this.repeatable;
    }

    @Override
    public void setBody(Body body) {
      try {
        this.repeatable = body.repeatable();
        body.writeTo(getBody());
      }
      catch (IOException ex) {
        throw new RuntimeException(ex);
      }
    }
  }

  public static class MyBean {

    private String string;

    public String getString() {
      return this.string;
    }

    public void setString(String string) {
      this.string = string;
    }
  }

  static class MockFileUpload<I extends FileItem<I>, F extends FileItemFactory<I>> extends AbstractFileUpload<MockHttpOutputMessage, I, F> {

    public MockFileUpload(F factory) {
      setFileItemFactory(factory);
    }

    @Override
    public FileItemInputIterator getItemIterator(final MockHttpOutputMessage request) throws FileUploadException, IOException {
      return super.getItemIterator(new MockContext(request));
    }

    @Override
    public Map<String, List<I>> parseParameterMap(final MockHttpOutputMessage request) throws FileUploadException {
      return parseParameterMap(new MockContext(request));
    }

    /**
     * Parses an <a href="https://www.ietf.org/rfc/rfc1867.txt">RFC 1867</a> compliant {@code multipart/form-data} stream.
     *
     * @param request The mock request to be parsed.
     * @return A list of {@code FileItem} instances parsed from the request, in the order that they were transmitted.
     * @throws FileUploadException if there are problems reading/parsing the request or storing files.
     */
    @Override
    public List<I> parseRequest(final MockHttpOutputMessage request) throws FileUploadException {
      return parseRequest(new MockContext(request));
    }

  }

  public static class MockContext extends AbstractRequestContext<MockHttpOutputMessage> {

    /**
     * Constructs a context for this request.
     *
     * @param request The request to which this context applies.
     */
    public MockContext(final MockHttpOutputMessage request) {
      super(request::getHeader, request::getContentLength, request);
    }

    /**
     * Gets the character encoding for the request.
     *
     * @return The character encoding for the request.
     */
    @Override
    public String getCharacterEncoding() {
      return "UTF-8";
    }

    /**
     * Gets the content type of the request.
     *
     * @return The content type of the request.
     */
    @Override
    public String getContentType() {
      return getRequest().getContentTypeAsString();
    }

    /**
     * Gets the input stream for the request.
     *
     * @return The input stream for the request.
     * @throws IOException if a problem occurs.
     */
    @Override
    public InputStream getInputStream() throws IOException {
      byte[] bodyAsBytes = getRequest().getBodyAsBytes();
      return new ByteArrayInputStream(bodyAsBytes);
    }

  }

}
