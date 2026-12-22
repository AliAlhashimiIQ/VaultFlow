package com.example

import org.junit.Assert.assertEquals
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** A missing or mismatched translation shows up here instead of on someone's phone. */
class StringsTest {
    private fun read(folder: String): Map<String, String> {
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/$folder/strings.xml")).documentElement.childNodes
        return (0 until nodes.length).map { nodes.item(it) }.filterIsInstance<Element>().filter { it.getAttribute("translatable") != "false" }
            .associate { "${it.tagName}/${it.getAttribute("name")}" to it.textContent }
    }

    @Test fun arabicHasEveryStringWithTheSameArguments() {
        val english = read("values")
        val arabic = read("values-ar")
        assertEquals(english.keys, arabic.keys)
        val argument = Regex("%\\d\\$[sd]")
        english.filterKeys { it.startsWith("string/") }.forEach { (key, text) ->
            assertEquals(key, argument.findAll(text).map { it.value }.toSet(), argument.findAll(arabic.getValue(key)).map { it.value }.toSet())
        }
    }
}
