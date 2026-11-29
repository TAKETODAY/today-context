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

package infra.http.converter.xml;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.XMLReader;
import org.xml.sax.helpers.DefaultHandler;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import javax.xml.transform.Source;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.sax.SAXSource;
import javax.xml.transform.stax.StAXSource;
import javax.xml.transform.stream.StreamSource;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParserFactory;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerException;
import javax.xml.transform.stream.StreamResult;

import java.io.InputStream;

import infra.core.io.ClassPathResource;
import infra.core.io.Resource;
import infra.core.testfixture.xml.XmlContent;
import infra.http.MediaType;
import infra.http.MockHttpInputMessage;
import infra.http.MockHttpOutputMessage;
import infra.http.converter.HttpMessageNotReadableException;
import infra.http.converter.HttpMessageNotWritableException;
import infra.util.FileCopyUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

/**
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
class SourceHttpMessageConverterTests {

  private static final String BODY = "<root>Hello World</root>";

  private SourceHttpMessageConverter<Source> converter;

  private String bodyExternal;

  @BeforeEach
  public void setup() throws IOException {
    converter = new SourceHttpMessageConverter<>();
    Resource external = new ClassPathResource("external.txt", getClass());

    bodyExternal = "<!DOCTYPE root SYSTEM \"https://192.168.28.42/1.jsp\" [" +
            "  <!ELEMENT root ANY >\n" +
            "  <!ENTITY ext SYSTEM \"" + external.getURI() + "\" >]><root>&ext;</root>";
  }

  @Test
  void translatesParserConfigurationAndInitializationFailures() throws Exception {
    var domFactory = mock(DocumentBuilderFactory.class);
    var saxFactory = mock(SAXParserFactory.class);
    var staxFactory = mock(XMLInputFactory.class);
    var configurationFailure = new ParserConfigurationException("parser unavailable");
    var streamFailure = new XMLStreamException("reader unavailable");
    willThrow(configurationFailure).given(domFactory).setFeature(anyString(), anyBoolean());
    given(domFactory.newDocumentBuilder()).willThrow(configurationFailure);
    given(saxFactory.newSAXParser()).willThrow(configurationFailure);
    given(staxFactory.createXMLStreamReader(any(InputStream.class))).willThrow(streamFailure);
    try (var dom = mockStatic(DocumentBuilderFactory.class);
            var sax = mockStatic(SAXParserFactory.class);
            var stax = mockStatic(XMLInputFactory.class)) {
      dom.when(DocumentBuilderFactory::newInstance).thenReturn(domFactory);
      sax.when(SAXParserFactory::newInstance).thenReturn(saxFactory);
      stax.when(XMLInputFactory::newInstance).thenReturn(staxFactory);
      var input = new MockHttpInputMessage(new byte[0]);
      assertThatExceptionOfType(HttpMessageNotReadableException.class)
              .isThrownBy(() -> this.converter.read(DOMSource.class, input))
              .withMessageStartingWith("Could not set feature").withCause(configurationFailure);
      assertThatExceptionOfType(HttpMessageNotReadableException.class)
              .isThrownBy(() -> this.converter.read(SAXSource.class, input))
              .withMessageStartingWith("Could not parse document").withCause(configurationFailure);
      assertThatExceptionOfType(HttpMessageNotReadableException.class)
              .isThrownBy(() -> this.converter.read(StAXSource.class, input))
              .withMessageStartingWith("Could not parse document").withCause(streamFailure);
    }
  }

  @Test
  void diagnosesDomParserNullPointerWhenDtdSupportIsDisabled() throws Exception {
    var factory = mock(DocumentBuilderFactory.class);
    var builder = mock(DocumentBuilder.class);
    var failure = new NullPointerException("parser failed");
    given(factory.newDocumentBuilder()).willReturn(builder);
    given(builder.parse(any(InputStream.class))).willThrow(failure);
    try (var factories = mockStatic(DocumentBuilderFactory.class)) {
      factories.when(DocumentBuilderFactory::newInstance).thenReturn(factory);
      var input = new MockHttpInputMessage(new byte[0]);
      assertThatExceptionOfType(HttpMessageNotReadableException.class)
              .isThrownBy(() -> this.converter.read(DOMSource.class, input))
              .withMessageContaining("DTD declarations").withCause(failure);
      this.converter.setSupportDtd(true);
      assertThatExceptionOfType(NullPointerException.class)
              .isThrownBy(() -> this.converter.read(DOMSource.class, input)).isSameAs(failure);
    }
  }

  @Test
  void reusesParsersAndRebuildsThemAfterConfigurationChanges() throws Exception {
    assertThat(this.converter.isSupportDtd()).isFalse();
    assertThat(this.converter.isProcessExternalEntities()).isFalse();
    byte[] bytes = BODY.getBytes(StandardCharsets.UTF_8);
    for (boolean enabled : new boolean[] { true, false }) {
      this.converter.setProcessExternalEntities(enabled);
      assertThat(this.converter.isProcessExternalEntities()).isEqualTo(enabled);
      assertThat(this.converter.isSupportDtd()).isTrue();
      for (int i = 0; i < 2; i++) {
        var dom = (DOMSource) this.converter.read(DOMSource.class, new MockHttpInputMessage(bytes));
        assertThat(((Document) dom.getNode()).getDocumentElement().getTextContent()).isEqualTo("Hello World");
        var sax = (SAXSource) this.converter.read(SAXSource.class, new MockHttpInputMessage(bytes));
        assertThat(sax.getInputSource().getByteStream().readAllBytes()).isEqualTo(bytes);
        var stax = (StAXSource) this.converter.read(StAXSource.class, new MockHttpInputMessage(bytes));
        var reader = stax.getXMLStreamReader();
        try {
          reader.nextTag();
          assertThat(reader.getElementText()).isEqualTo("Hello World");
        }
        finally {
          reader.close();
        }
      }
    }
  }

  @Test
  void reportsUnsupportedSourceTypesAndInvalidTransformInput() {
    class CustomSource extends StreamSource { }
    var input = new MockHttpInputMessage(BODY.getBytes(StandardCharsets.UTF_8));
    assertThatExceptionOfType(HttpMessageNotReadableException.class)
            .isThrownBy(() -> this.converter.read(CustomSource.class, input))
            .withMessageContaining("Only DOMSource, SAXSource, StAXSource, and StreamSource are supported");
    var malformed = new StreamSource(new java.io.StringReader("<root>"));
    assertThatExceptionOfType(HttpMessageNotWritableException.class)
            .isThrownBy(() -> this.converter.write(malformed, null, new MockHttpOutputMessage()))
            .withMessageContaining("Could not transform");
  }

  @Test
  public void canRead() {
    assertThat(converter.canRead(Source.class, new MediaType("application", "xml"))).isTrue();
    assertThat(converter.canRead(Source.class, new MediaType("application", "soap+xml"))).isTrue();
  }

  @Test
  public void canWrite() {
    assertThat(converter.canWrite(Source.class, new MediaType("application", "xml"))).isTrue();
    assertThat(converter.canWrite(Source.class, new MediaType("application", "soap+xml"))).isTrue();
    assertThat(converter.canWrite(Source.class, MediaType.ALL)).isTrue();
  }

  @Test
  public void readDOMSource() throws Exception {
    MockHttpInputMessage inputMessage = new MockHttpInputMessage(BODY.getBytes(StandardCharsets.UTF_8));
    inputMessage.getHeaders().setContentType(MediaType.APPLICATION_XML);
    DOMSource result = (DOMSource) converter.read(DOMSource.class, inputMessage);
    Document document = (Document) result.getNode();
    assertThat(document.getDocumentElement().getLocalName()).as("Invalid result").isEqualTo("root");
  }

  @Test
  public void readDOMSourceExternal() throws Exception {
    MockHttpInputMessage inputMessage = new MockHttpInputMessage(bodyExternal.getBytes(StandardCharsets.UTF_8));
    inputMessage.getHeaders().setContentType(MediaType.APPLICATION_XML);
    converter.setSupportDtd(true);
    DOMSource result = (DOMSource) converter.read(DOMSource.class, inputMessage);
    Document document = (Document) result.getNode();
    assertThat(document.getDocumentElement().getLocalName()).as("Invalid result").isEqualTo("root");
    assertThat(document.getDocumentElement().getTextContent()).as("Invalid result").isNotEqualTo("Foo Bar");
  }

  @Test
  public void readDomSourceWithXmlBomb() throws Exception {
    // https://en.wikipedia.org/wiki/Billion_laughs
    // https://msdn.microsoft.com/en-us/magazine/ee335713.aspx
    String content = """
            <?xml version="1.0"?>
            <!DOCTYPE lolz [
            	<!ENTITY lol "lol">
            	<!ELEMENT lolz (#PCDATA)>
            	<!ENTITY lol1 "&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;">
            	<!ENTITY lol2 "&lol1;&lol1;&lol1;&lol1;&lol1;&lol1;&lol1;&lol1;&lol1;&lol1;">
            	<!ENTITY lol3 "&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;">
            	<!ENTITY lol4 "&lol3;&lol3;&lol3;&lol3;&lol3;&lol3;&lol3;&lol3;&lol3;&lol3;">
            	<!ENTITY lol5 "&lol4;&lol4;&lol4;&lol4;&lol4;&lol4;&lol4;&lol4;&lol4;&lol4;">
            	<!ENTITY lol6 "&lol5;&lol5;&lol5;&lol5;&lol5;&lol5;&lol5;&lol5;&lol5;&lol5;">
            	<!ENTITY lol7 "&lol6;&lol6;&lol6;&lol6;&lol6;&lol6;&lol6;&lol6;&lol6;&lol6;">
            	<!ENTITY lol8 "&lol7;&lol7;&lol7;&lol7;&lol7;&lol7;&lol7;&lol7;&lol7;&lol7;">
            	<!ENTITY lol9 "&lol8;&lol8;&lol8;&lol8;&lol8;&lol8;&lol8;&lol8;&lol8;&lol8;">
            ]>
            <root>&lol9;</root>""";
    MockHttpInputMessage inputMessage = new MockHttpInputMessage(content.getBytes(StandardCharsets.UTF_8));

    assertThatExceptionOfType(HttpMessageNotReadableException.class).isThrownBy(() ->
                    this.converter.read(DOMSource.class, inputMessage))
            .withMessageContaining("DOCTYPE");
  }

  @Test
  public void readSAXSource() throws Exception {
    MockHttpInputMessage inputMessage = new MockHttpInputMessage(BODY.getBytes(StandardCharsets.UTF_8));
    inputMessage.getHeaders().setContentType(MediaType.APPLICATION_XML);
    SAXSource result = (SAXSource) converter.read(SAXSource.class, inputMessage);
    InputSource inputSource = result.getInputSource();
    String s = FileCopyUtils.copyToString(new InputStreamReader(inputSource.getByteStream()));
    assertThat(XmlContent.from(s)).isSimilarTo(BODY);
  }

  @Test
  public void readSAXSourceExternal() throws Exception {
    MockHttpInputMessage inputMessage = new MockHttpInputMessage(bodyExternal.getBytes(StandardCharsets.UTF_8));
    inputMessage.getHeaders().setContentType(MediaType.APPLICATION_XML);
    converter.setSupportDtd(true);
    SAXSource result = (SAXSource) converter.read(SAXSource.class, inputMessage);
    InputSource inputSource = result.getInputSource();
    XMLReader reader = result.getXMLReader();
    reader.setContentHandler(new DefaultHandler() {
      @Override
      public void characters(char[] ch, int start, int length) {
        String s = new String(ch, start, length);
        assertThat(s).as("Invalid result").isNotEqualTo("Foo Bar");
      }
    });
    reader.parse(inputSource);
  }

  @Test
  public void readSAXSourceWithXmlBomb() throws Exception {
    // https://en.wikipedia.org/wiki/Billion_laughs
    // https://msdn.microsoft.com/en-us/magazine/ee335713.aspx
    String content = """
            <?xml version="1.0"?>
            <!DOCTYPE lolz [
            	<!ENTITY lol "lol">
            	<!ELEMENT lolz (#PCDATA)>
            	<!ENTITY lol1 "&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;">
            	<!ENTITY lol2 "&lol1;&lol1;&lol1;&lol1;&lol1;&lol1;&lol1;&lol1;&lol1;&lol1;">
            	<!ENTITY lol3 "&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;">
            	<!ENTITY lol4 "&lol3;&lol3;&lol3;&lol3;&lol3;&lol3;&lol3;&lol3;&lol3;&lol3;">
            	<!ENTITY lol5 "&lol4;&lol4;&lol4;&lol4;&lol4;&lol4;&lol4;&lol4;&lol4;&lol4;">
            	<!ENTITY lol6 "&lol5;&lol5;&lol5;&lol5;&lol5;&lol5;&lol5;&lol5;&lol5;&lol5;">
            	<!ENTITY lol7 "&lol6;&lol6;&lol6;&lol6;&lol6;&lol6;&lol6;&lol6;&lol6;&lol6;">
            	<!ENTITY lol8 "&lol7;&lol7;&lol7;&lol7;&lol7;&lol7;&lol7;&lol7;&lol7;&lol7;">
            	<!ENTITY lol9 "&lol8;&lol8;&lol8;&lol8;&lol8;&lol8;&lol8;&lol8;&lol8;&lol8;">
            ]>
            <root>&lol9;</root>""";

    MockHttpInputMessage inputMessage = new MockHttpInputMessage(content.getBytes(StandardCharsets.UTF_8));
    SAXSource result = (SAXSource) this.converter.read(SAXSource.class, inputMessage);

    InputSource inputSource = result.getInputSource();
    XMLReader reader = result.getXMLReader();
    assertThatExceptionOfType(SAXException.class)
            .isThrownBy(() -> reader.parse(inputSource)).withMessageContaining("DOCTYPE");
  }

  @Test
  public void readStAXSource() throws Exception {
    MockHttpInputMessage inputMessage = new MockHttpInputMessage(BODY.getBytes(StandardCharsets.UTF_8));
    inputMessage.getHeaders().setContentType(MediaType.APPLICATION_XML);
    StAXSource result = (StAXSource) converter.read(StAXSource.class, inputMessage);
    XMLStreamReader streamReader = result.getXMLStreamReader();
    assertThat(streamReader.hasNext()).isTrue();
    streamReader.nextTag();
    String s = streamReader.getLocalName();
    assertThat(s).isEqualTo("root");
    s = streamReader.getElementText();
    assertThat(s).isEqualTo("Hello World");
    streamReader.close();
  }

  @Test
  public void readStAXSourceExternal() throws Exception {
    MockHttpInputMessage inputMessage = new MockHttpInputMessage(bodyExternal.getBytes(StandardCharsets.UTF_8));
    inputMessage.getHeaders().setContentType(MediaType.APPLICATION_XML);
    converter.setSupportDtd(true);
    StAXSource result = (StAXSource) converter.read(StAXSource.class, inputMessage);
    XMLStreamReader streamReader = result.getXMLStreamReader();
    assertThat(streamReader.hasNext()).isTrue();
    streamReader.next();
    streamReader.next();
    String s = streamReader.getLocalName();
    assertThat(s).isEqualTo("root");
    try {
      s = streamReader.getElementText();
      assertThat(s).isNotEqualTo("Foo Bar");
    }
    catch (XMLStreamException ex) {
      // Some parsers raise a parse exception
    }
    streamReader.close();
  }

  @Test
  public void readStAXSourceWithXmlBomb() throws Exception {
    // https://en.wikipedia.org/wiki/Billion_laughs
    // https://msdn.microsoft.com/en-us/magazine/ee335713.aspx
    String content = """
            <?xml version="1.0"?>
            <!DOCTYPE lolz [
            	<!ENTITY lol "lol">
            	<!ELEMENT lolz (#PCDATA)>
            	<!ENTITY lol1 "&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;">
            	<!ENTITY lol2 "&lol1;&lol1;&lol1;&lol1;&lol1;&lol1;&lol1;&lol1;&lol1;&lol1;">
            	<!ENTITY lol3 "&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;">
            	<!ENTITY lol4 "&lol3;&lol3;&lol3;&lol3;&lol3;&lol3;&lol3;&lol3;&lol3;&lol3;">
            	<!ENTITY lol5 "&lol4;&lol4;&lol4;&lol4;&lol4;&lol4;&lol4;&lol4;&lol4;&lol4;">
            	<!ENTITY lol6 "&lol5;&lol5;&lol5;&lol5;&lol5;&lol5;&lol5;&lol5;&lol5;&lol5;">
            	<!ENTITY lol7 "&lol6;&lol6;&lol6;&lol6;&lol6;&lol6;&lol6;&lol6;&lol6;&lol6;">
            	<!ENTITY lol8 "&lol7;&lol7;&lol7;&lol7;&lol7;&lol7;&lol7;&lol7;&lol7;&lol7;">
            	<!ENTITY lol9 "&lol8;&lol8;&lol8;&lol8;&lol8;&lol8;&lol8;&lol8;&lol8;&lol8;">
            ]>
            <root>&lol9;</root>""";
    MockHttpInputMessage inputMessage = new MockHttpInputMessage(content.getBytes(StandardCharsets.UTF_8));
    StAXSource result = (StAXSource) this.converter.read(StAXSource.class, inputMessage);

    XMLStreamReader streamReader = result.getXMLStreamReader();
    assertThat(streamReader.hasNext()).isTrue();
    streamReader.next();
    streamReader.next();
    String s = streamReader.getLocalName();
    assertThat(s).isEqualTo("root");
    assertThatExceptionOfType(XMLStreamException.class)
            .isThrownBy(streamReader::getElementText).withMessageContaining("\"lol9\"");
  }

  @Test
  public void readStreamSource() throws Exception {
    MockHttpInputMessage inputMessage = new MockHttpInputMessage(BODY.getBytes(StandardCharsets.UTF_8));
    inputMessage.getHeaders().setContentType(MediaType.APPLICATION_XML);
    StreamSource result = (StreamSource) converter.read(StreamSource.class, inputMessage);
    String s = FileCopyUtils.copyToString(new InputStreamReader(result.getInputStream()));
    assertThat(XmlContent.of(s)).isSimilarTo(BODY);
  }

  @Test
  public void readSource() throws Exception {
    MockHttpInputMessage inputMessage = new MockHttpInputMessage(BODY.getBytes(StandardCharsets.UTF_8));
    inputMessage.getHeaders().setContentType(MediaType.APPLICATION_XML);
    converter.read(Source.class, inputMessage);
  }

  @Test
  public void writeDOMSource() throws Exception {
    DocumentBuilderFactory documentBuilderFactory = DocumentBuilderFactory.newInstance();
    documentBuilderFactory.setNamespaceAware(true);
    Document document = documentBuilderFactory.newDocumentBuilder().newDocument();
    Element rootElement = document.createElement("root");
    document.appendChild(rootElement);
    rootElement.setTextContent("Hello World");
    DOMSource domSource = new DOMSource(document);

    MockHttpOutputMessage outputMessage = new MockHttpOutputMessage();
    assertThat(converter.supportsRepeatableWrites(domSource)).isTrue();
    converter.write(domSource, null, outputMessage);
    assertThat(XmlContent.of(outputMessage.getBodyAsString(StandardCharsets.UTF_8)))
            .isSimilarTo("<root>Hello World</root>");
    assertThat(outputMessage.getHeaders().getContentType())
            .as("Invalid content-type").isEqualTo(MediaType.APPLICATION_XML);
    assertThat(outputMessage.getHeaders().getContentLength())
            .as("Invalid content-length").isEqualTo(outputMessage.getBodyAsBytes().length);
  }

  @Test
  public void writeSAXSource() throws Exception {
    String xml = "<root>Hello World</root>";
    SAXSource saxSource = new SAXSource(new InputSource(new StringReader(xml)));

    MockHttpOutputMessage outputMessage = new MockHttpOutputMessage();
    assertThat(converter.supportsRepeatableWrites(saxSource)).isFalse();
    converter.write(saxSource, null, outputMessage);
    assertThat(XmlContent.of(outputMessage.getBodyAsString(StandardCharsets.UTF_8)))
            .isSimilarTo("<root>Hello World</root>");
    assertThat(outputMessage.getHeaders().getContentType())
            .as("Invalid content-type").isEqualTo(MediaType.APPLICATION_XML);
  }

  @Test
  public void writeStreamSource() throws Exception {
    String xml = "<root>Hello World</root>";
    StreamSource streamSource = new StreamSource(new StringReader(xml));

    MockHttpOutputMessage outputMessage = new MockHttpOutputMessage();
    assertThat(converter.supportsRepeatableWrites(streamSource)).isFalse();
    converter.write(streamSource, null, outputMessage);
    assertThat(XmlContent.of(outputMessage.getBodyAsString(StandardCharsets.UTF_8)))
            .isSimilarTo("<root>Hello World</root>");
    assertThat(outputMessage.getHeaders().getContentType())
            .as("Invalid content-type").isEqualTo(MediaType.APPLICATION_XML);
  }

}
