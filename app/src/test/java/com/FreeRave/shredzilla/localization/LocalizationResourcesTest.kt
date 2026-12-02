package com.FreeRave.shredzilla.localization

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Protects against partial translations and crashes from mismatched formatting arguments. */
class LocalizationResourcesTest {
    private val resources = File("src/main/res")
    private val locales = listOf("ar", "de", "fr", "ru")
    private val format = Regex("%(\\d+)\\\$[-+0-9.]*([sdf])")

    private fun strings(directory: File): Map<String, String> = buildMap {
        directory.listFiles { file -> file.extension == "xml" }!!.forEach { file ->
            val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
            val nodes = document.getElementsByTagName("string")
            for (index in 0 until nodes.length) {
                val node = nodes.item(index) as Element
                if (node.getAttribute("translatable") == "false") continue
                val name = node.getAttribute("name")
                assertTrue("Duplicate resource $directory/$name", name !in this)
                put(name, node.textContent)
            }
        }
    }

    @Test fun allLanguagesCoverEveryStringWithCompatibleArguments() {
        val english = strings(File(resources, "values"))
        assertTrue(english.size > 900)
        locales.forEach { language ->
            val translated = strings(File(resources, "values-$language"))
            assertEquals("Missing or extra strings in $language", english.keys, translated.keys)
            english.forEach { (name, value) ->
                val arguments: (String) -> List<String> = { text ->
                    format.findAll(text.replace("%%", "")).map { it.groupValues[1] + it.groupValues[2] }.sorted().toList()
                }
                assertTrue("Empty $language/$name", translated.getValue(name).isNotBlank())
                assertEquals("Incompatible placeholders in $language/$name", arguments(value), arguments(translated.getValue(name)))
            }
        }
    }

    @Test fun arabicAndRussianIncludeTheirPluralForms() {
        val expected = mapOf("ar" to setOf("zero", "one", "two", "few", "many", "other"),
            "ru" to setOf("one", "few", "many", "other"))
        expected.forEach { (language, forms) ->
            val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(resources, "values-$language/plurals.xml"))
            val plurals = document.getElementsByTagName("plurals")
            assertTrue(plurals.length >= 9)
            for (index in 0 until plurals.length) {
                val plural = plurals.item(index) as Element
                val items = plural.getElementsByTagName("item")
                val quantities = (0 until items.length).map { (items.item(it) as Element).getAttribute("quantity") }.toSet()
                assertEquals("Missing plural form: $language/${plural.getAttribute("name")}", forms, quantities)
            }
        }
    }
}
