package com.htmlsplit.backend.service;

import java.io.IOException;
import java.io.StringReader;
import java.util.Set;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.springframework.stereotype.Service;
import org.w3c.dom.Attr;
import org.w3c.dom.CDATASection;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

@Service
public class XmlSanitizationService {

    private static final Set<String> DROPPED_ATTRIBUTE_NAMES = Set.of(
        "Ignorable",
        "paraId",
        "textId",
        "rsidR",
        "rsidRDefault",
        "rsidP",
        "rsidRPr",
        "rsidTr",
        "rsidDel",
        "rsidSect"
    );

    private static final Set<String> PRESERVED_EMPTY_ELEMENTS = Set.of(
        "br",
        "tab",
        "cr"
    );

    private static final Set<String> PARAGRAPH_LIKE_ELEMENTS = Set.of(
        "p"
    );

    private static final java.util.Map<String, String> HEADING_STYLE_MAP = java.util.Map.ofEntries(
        java.util.Map.entry("Heading1", "h1"),
        java.util.Map.entry("Heading2", "h2"),
        java.util.Map.entry("Heading3", "h3"),
        java.util.Map.entry("Heading4", "h4"),
        java.util.Map.entry("Heading5", "h5"),
        java.util.Map.entry("Heading6", "h6"),
        java.util.Map.entry("Title", "h1"),
        java.util.Map.entry("Subtitle", "h2"),
        java.util.Map.entry("TOCHeading", "h2"),
        java.util.Map.entry("TOC1", "h3"),
        java.util.Map.entry("TOC2", "h4")
    );

    private static final Set<String> SKIPPED_MERGED_TEXT_ELEMENTS = Set.of(
        "pPr",
        "rPr",
        "sectPr",
        "drawing",
        "anchor",
        "inline",
        "graphic",
        "graphicData",
        "pic",
        "pict",
        "object",
        "shape",
        "imagedata"
    );

    public String sanitize(String xmlContent) {
        try {
            Document document = parse(xmlContent);
            StringBuilder builder = new StringBuilder();
            appendNode(document.getDocumentElement(), builder, 0);
            return builder.toString();
        } catch (Exception exception) {
            throw new IllegalArgumentException("XML 清洗失败");
        }
    }

    private Document parse(String xmlContent) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");

        DocumentBuilder builder = factory.newDocumentBuilder();
        return builder.parse(new InputSource(new StringReader(xmlContent)));
    }

    private boolean appendNode(Node node, StringBuilder builder, int depth) throws IOException, SAXException {
        if (node == null) {
            return false;
        }

        return switch (node.getNodeType()) {
            case Node.ELEMENT_NODE -> appendElement((Element) node, builder, depth);
            case Node.TEXT_NODE, Node.CDATA_SECTION_NODE -> appendText(node, builder, depth);
            default -> false;
        };
    }

    private boolean appendElement(Element element, StringBuilder builder, int depth) throws IOException, SAXException {
        String elementName = localNameOf(element);

        if (PARAGRAPH_LIKE_ELEMENTS.contains(elementName)) {
            return appendMergedTextElement(element, elementName, builder, depth);
        }

        StringBuilder contentBuilder = new StringBuilder();
        NodeList childNodes = element.getChildNodes();
        boolean hasElementChild = false;
        boolean hasContent = false;

        for (int index = 0; index < childNodes.getLength(); index++) {
            Node child = childNodes.item(index);
            if (child.getNodeType() == Node.ELEMENT_NODE) {
                hasElementChild = true;
            }
            if (appendNode(child, contentBuilder, depth + 1)) {
                hasContent = true;
            }
        }

        StringBuilder attributesBuilder = new StringBuilder();
        boolean hasAttributes = appendAttributes(element.getAttributes(), attributesBuilder);
        boolean shouldKeep = hasAttributes || hasContent || PRESERVED_EMPTY_ELEMENTS.contains(elementName);

        if (!shouldKeep) {
            return false;
        }

        indent(builder, depth);
        builder.append('<').append(elementName);
        builder.append(attributesBuilder);

        if (!hasContent) {
            builder.append(" />\n");
            return true;
        }

        if (hasElementChild) {
            builder.append(">\n");
            builder.append(contentBuilder);
            indent(builder, depth);
            builder.append("</").append(elementName).append(">\n");
            return true;
        }

        String textContent = contentBuilder.toString().trim();
        if (textContent.isEmpty()) {
            builder.append(" />\n");
            return true;
        }

        builder.append('>').append(textContent).append("</").append(elementName).append(">\n");
        return true;
    }

    private boolean appendMergedTextElement(Element element, String elementName, StringBuilder builder, int depth) {
        StringBuilder mergedTextBuilder = new StringBuilder();
        collectMergedText(element, mergedTextBuilder);
        String mergedText = mergedTextBuilder.toString().replaceAll("[ \\t]+", " ").trim();

        StringBuilder attributesBuilder = new StringBuilder();
        boolean hasAttributes = appendAttributes(element.getAttributes(), attributesBuilder);
        if (mergedText.isEmpty() && !hasAttributes) {
            return false;
        }

        String outputTagName = resolveOutputTagName(element, elementName);

        indent(builder, depth);
        builder.append('<').append(outputTagName).append(attributesBuilder);

        if (mergedText.isEmpty()) {
            builder.append(" />\n");
            return true;
        }

        builder.append('>').append(escape(mergedText)).append("</").append(outputTagName).append(">\n");
        return true;
    }

    private String resolveOutputTagName(Element element, String fallbackTagName) {
        NodeList pPrList = element.getElementsByTagNameNS("*", "pPr");
        if (pPrList.getLength() == 0) {
            return fallbackTagName;
        }

        Element pPr = (Element) pPrList.item(0);

        NodeList outlineLvlList = pPr.getElementsByTagNameNS("*", "outlineLvl");
        if (outlineLvlList.getLength() > 0) {
            Element outlineLvl = (Element) outlineLvlList.item(0);
            String levelVal = getAttributeValue(outlineLvl, "val");
            if (levelVal != null && !levelVal.isBlank()) {
                try {
                    int level = Integer.parseInt(levelVal);
                    if (level >= 0 && level <= 5) {
                        return "h" + (level + 1);
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        }

        NodeList pStyleList = pPr.getElementsByTagNameNS("*", "pStyle");
        if (pStyleList.getLength() == 0) {
            return fallbackTagName;
        }

        Element pStyle = (Element) pStyleList.item(0);
        String styleVal = getAttributeValue(pStyle, "val");

        if (styleVal == null || styleVal.isBlank()) {
            return fallbackTagName;
        }

        String mappedTag = HEADING_STYLE_MAP.get(styleVal);
        return mappedTag != null ? mappedTag : fallbackTagName;
    }

    private String getAttributeValue(Element element, String localAttrName) {
        String value = element.getAttribute("w:" + localAttrName);
        if (value != null && !value.isBlank()) {
            return value;
        }
        value = element.getAttributeNS("*", localAttrName);
        if (value != null && !value.isBlank()) {
            return value;
        }
        NamedNodeMap attrs = element.getAttributes();
        for (int i = 0; i < attrs.getLength(); i++) {
            Attr attr = (Attr) attrs.item(i);
            if (localAttrName.equals(localNameOf(attr))) {
                return attr.getValue();
            }
        }
        return null;
    }

    private boolean appendAttributes(NamedNodeMap attributes, StringBuilder builder) {
        boolean hasAttributes = false;

        for (int index = 0; index < attributes.getLength(); index++) {
            Attr attribute = (Attr) attributes.item(index);
            if (shouldDrop(attribute)) {
                continue;
            }

            hasAttributes = true;
            builder
                .append(' ')
                .append(localNameOf(attribute))
                .append("=\"")
                .append(escape(attribute.getValue().trim()))
                .append('"');
        }

        return hasAttributes;
    }

    private boolean appendText(Node node, StringBuilder builder, int depth) {
        String text = node instanceof CDATASection ? node.getNodeValue() : normalizeWhitespace(node.getNodeValue());
        if (text.isBlank()) {
            return false;
        }

        if (depth > 0) {
            indent(builder, depth);
        }
        builder.append(escape(text));
        if (depth > 0) {
            builder.append('\n');
        }
        return true;
    }

    private void collectMergedText(Node node, StringBuilder builder) {
        if (node == null) {
            return;
        }

        switch (node.getNodeType()) {
            case Node.TEXT_NODE, Node.CDATA_SECTION_NODE -> appendMergedTextValue(node.getNodeValue(), builder);
            case Node.ELEMENT_NODE -> {
                String elementName = localNameOf(node);

                if (SKIPPED_MERGED_TEXT_ELEMENTS.contains(elementName)) {
                    return;
                }

                if ("tab".equals(elementName)) {
                    builder.append(' ');
                    return;
                }

                if ("br".equals(elementName) || "cr".equals(elementName)) {
                    builder.append('\n');
                    return;
                }

                NodeList childNodes = node.getChildNodes();
                for (int index = 0; index < childNodes.getLength(); index++) {
                    collectMergedText(childNodes.item(index), builder);
                }
            }
            default -> {
            }
        }
    }

    private void appendMergedTextValue(String value, StringBuilder builder) {
        if (value == null || value.isBlank()) {
            return;
        }

        String normalized = value.replaceAll("\\s+", " ");
        if (builder.isEmpty()) {
            builder.append(normalized.trim());
            return;
        }

        boolean previousEndsWithWhitespace = Character.isWhitespace(builder.charAt(builder.length() - 1));
        boolean nextStartsWithWhitespace = Character.isWhitespace(normalized.charAt(0));

        if (previousEndsWithWhitespace && nextStartsWithWhitespace) {
            builder.append(normalized.trim());
            return;
        }

        builder.append(normalized);
    }

    private boolean shouldDrop(Attr attribute) {
        String name = attribute.getName();
        String localName = localNameOf(attribute);
        return name.equals("xmlns")
            || name.startsWith("xmlns:")
            || localName.startsWith("rsid")
            || DROPPED_ATTRIBUTE_NAMES.contains(localName);
    }

    private String localNameOf(Node node) {
        if (node.getLocalName() != null && !node.getLocalName().isBlank()) {
            return node.getLocalName();
        }

        String nodeName = node.getNodeName();
        int separatorIndex = nodeName.indexOf(':');
        return separatorIndex >= 0 ? nodeName.substring(separatorIndex + 1) : nodeName;
    }

    private String normalizeWhitespace(String value) {
        return value == null ? "" : value.replaceAll("\\s+", " ").trim();
    }

    private String escape(String value) {
        return value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;");
    }

    private void indent(StringBuilder builder, int depth) {
        builder.append("  ".repeat(Math.max(0, depth)));
    }
}
