package com.devcareer.job.source.work24;

import com.devcareer.job.source.JobSourceException;
import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/** 작은 DOM 도우미. 외부 엔티티(DOCTYPE)는 거부한다. */
final class Xml {

	private Xml() {
	}

	static Element parse(String body) {
		try {
			DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
			factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
			DocumentBuilder builder = factory.newDocumentBuilder();
			builder.setErrorHandler(new DefaultHandler());
			return builder.parse(new InputSource(new StringReader(body.strip()))).getDocumentElement();
		}
		catch (ParserConfigurationException | SAXException | IOException e) {
			throw new JobSourceException("고용24 응답이 올바른 XML 이 아닙니다");
		}
	}

	static List<Element> children(Element parent, String name) {
		List<Element> result = new ArrayList<>();
		if (parent != null) {
			for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
				if (node instanceof Element element && element.getTagName().equals(name)) {
					result.add(element);
				}
			}
		}
		return result;
	}

	static Element child(Element parent, String name) {
		List<Element> found = children(parent, name);
		return found.isEmpty() ? null : found.getFirst();
	}

	static String text(Element parent, String name) {
		Element element = child(parent, name);
		if (element == null) {
			return null;
		}
		String value = element.getTextContent().strip();
		return value.isEmpty() ? null : value;
	}
}
