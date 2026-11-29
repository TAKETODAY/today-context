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

package infra.util.xml;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.AttributesImpl;

import java.util.stream.Stream;

import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;
import javax.xml.transform.Result;

import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;

/**
 * @author Arjen Poutsma
 */
class StaxStreamHandlerTests extends AbstractStaxHandlerTests {

  @Test
  void forwardsSystemAndPublicDtdDeclarations() throws Exception {
    XMLStreamWriter writer = mock(XMLStreamWriter.class);
    var handler = new StaxStreamHandler(writer);

    handler.startDTD("root", null, "root.dtd");
    handler.endDTD();
    handler.startDTD("root", "-//Example//DTD ROOT//EN", "root.dtd");
    handler.endDTD();

    then(writer).should().writeDTD("<!DOCTYPE root SYSTEM \"root.dtd\">");
    then(writer).should().writeDTD("<!DOCTYPE root PUBLIC \"-//Example//DTD ROOT//EN\" \"root.dtd\">");
  }

  @Test
  void writesOnlyTheSelectedWhitespaceAndIgnoresSkippedEntities() throws Exception {
    XMLStreamWriter writer = mock(XMLStreamWriter.class);
    var handler = new StaxStreamHandler(writer);

    handler.ignorableWhitespace("x \ny".toCharArray(), 1, 2);
    handler.skippedEntity("unused");

    then(writer).should().writeCharacters(" \n");
    then(writer).shouldHaveNoMoreInteractions();
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("writerFailures")
  void translatesWriterFailuresToSaxExceptions(WriterFailure callback) throws Exception {
    XMLStreamWriter writer = mock(XMLStreamWriter.class);
    var handler = new StaxStreamHandler(writer);
    handler.startDocument();
    XMLStreamException failure = new XMLStreamException("output failed");
    callback.stub().invoke(willThrow(failure).given(writer));

    assertThatExceptionOfType(SAXException.class).isThrownBy(() -> callback.event().invoke(handler))
            .withMessageContaining("Could not handle " + callback.name())
            .withCause(failure);
  }

  static Stream<WriterFailure> writerFailures() {
    return Stream.of(
            new WriterFailure("startDocument", XMLStreamWriter::writeStartDocument, StaxStreamHandler::startDocument),
            new WriterFailure("endDocument", XMLStreamWriter::writeEndDocument, StaxStreamHandler::endDocument),
            new WriterFailure("startElement", writer -> writer.writeStartElement("", "root", ""),
                    handler -> handler.startElement("", "root", "root", new AttributesImpl())),
            new WriterFailure("endElement", XMLStreamWriter::writeEndElement,
                    handler -> handler.endElement("", "root", "root")),
            new WriterFailure("characters", writer -> writer.writeCharacters("foo"),
                    handler -> handler.characters("foo".toCharArray(), 0, 3)),
            new WriterFailure("ignorableWhitespace", writer -> writer.writeCharacters(" "),
                    handler -> handler.ignorableWhitespace(" ".toCharArray(), 0, 1)),
            new WriterFailure("processingInstruction", writer -> writer.writeProcessingInstruction("pi", "data"),
                    handler -> handler.processingInstruction("pi", "data")),
            new WriterFailure("startDTD", writer -> writer.writeDTD("<!DOCTYPE root SYSTEM \"root.dtd\">"),
                    handler -> handler.startDTD("root", null, "root.dtd")),
            new WriterFailure("comment", writer -> writer.writeComment("note"),
                    handler -> handler.comment("note".toCharArray(), 0, 4)));
  }

  private record WriterFailure(String name, Callback<XMLStreamWriter> stub, Callback<StaxStreamHandler> event) {

    @Override
    public String toString() {
      return name;
    }

  }

  @FunctionalInterface
  private interface Callback<T> {
    void invoke(T target) throws Exception;
  }

  @Override
  protected AbstractStaxHandler createStaxHandler(Result result) throws XMLStreamException {
    XMLOutputFactory outputFactory = XMLOutputFactory.newFactory();
    XMLStreamWriter streamWriter = outputFactory.createXMLStreamWriter(result);
    return new StaxStreamHandler(streamWriter);
  }

}
