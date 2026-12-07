package com.tidalwatch.core

import com.tidalwatch.core.catalog.PortCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PortCatalogTest {
    @Test fun searchIgnoresAccentsCaseAndUsesAliases() {
        assertEquals("les-sables", PortCatalog.search("sables d olonne").single().id)
        assertEquals("boucau", PortCatalog.search("BIARRITZ").single().id)
        assertTrue(PortCatalog.search("bretagne").size >= 2)
        assertEquals("saint-malo", PortCatalog.search("Saint-Malo").first().id)
    }

    @Test fun nantesHasNoInventedDataAndRedirects() {
        val nantes = PortCatalog.require("nantes")
        assertFalse(nantes.dataAvailable)
        assertEquals("saint-nazaire", nantes.alternativeId)
    }

    @Test fun nearestSkipsPortsWithoutData() {
        val (port, km) = PortCatalog.nearest(47.2184, -1.5536) // centre de Nantes
        // Un vrai marégraphe nantais du monde entier, jamais la fiche « Nantes » sans données.
        assertTrue(port.name, port.name.startsWith("Nantes") && port.id != "nantes" && port.dataAvailable)
        assertTrue(km < 10)
    }
}
