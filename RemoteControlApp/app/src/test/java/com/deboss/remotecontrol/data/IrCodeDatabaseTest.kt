package com.deboss.remotecontrol.data

import com.google.gson.Gson
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

/**
 * Vérifie l'intégrité de assets/ir_codes.json SANS avoir besoin d'un appareil Android
 * (test JVM pur, exécuté automatiquement par `gradle test` / dans le CI GitHub Actions).
 *
 * Ce test existe directement à cause d'un bug réel qu'on a eu : un motif NEC de longueur
 * impaire, qui aurait fait planter ConsumerIrManager.transmit() au moment de l'envoi
 * (l'API Android exige un nombre pair d'éléments : chaque impulsion "on" doit être suivie
 * d'un "off"). Ce test empêche que ça se reproduise silencieusement si la base est modifiée
 * plus tard sans repasser par le script générateur.
 */
class IrCodeDatabaseTest {

    private fun loadDatabase(): IrCodeDatabase {
        // Le dossier de travail des tests Gradle est le module `app/`, d'où le chemin relatif.
        val jsonFile = File("src/main/assets/ir_codes.json")
        val json = jsonFile.readText()
        return Gson().fromJson(json, IrCodeDatabase::class.java)
    }

    @Test
    fun `toutes les marques ont au moins un code`() {
        val db = loadDatabase()
        assertTrue("La base ne doit pas être vide", db.brands.isNotEmpty())
        db.brands.forEach { brand ->
            assertTrue("${brand.brand} n'a aucun code", brand.codes.isNotEmpty())
        }
    }

    @Test
    fun `tous les motifs ont une longueur paire (obligatoire pour ConsumerIrManager)`() {
        val db = loadDatabase()
        db.brands.forEach { brand ->
            brand.codes.forEach { (action, code) ->
                assertTrue(
                    "${brand.brand} / $action a une longueur impaire (${code.pattern.size}) — " +
                        "ça ferait planter l'envoi sur un vrai téléphone",
                    code.pattern.size % 2 == 0
                )
            }
        }
    }

    @Test
    fun `toutes les durees sont strictement positives`() {
        val db = loadDatabase()
        db.brands.forEach { brand ->
            brand.codes.forEach { (action, code) ->
                assertFalse(
                    "${brand.brand} / $action contient une durée nulle ou négative",
                    code.pattern.any { it <= 0 }
                )
            }
        }
    }

    @Test
    fun `la frequence porteuse est realiste (entre 30kHz et 60kHz)`() {
        val db = loadDatabase()
        db.brands.forEach { brand ->
            brand.codes.forEach { (action, code) ->
                assertTrue(
                    "${brand.brand} / $action a une fréquence suspecte : ${code.frequencyHz}Hz",
                    code.frequencyHz in 30_000..60_000
                )
            }
        }
    }

    @Test
    fun `la recherche de marque par texte fonctionne pour les marques connues`() {
        val db = loadDatabase()
        val samsung = db.brands.first { it.brand.equals("Samsung", ignoreCase = true) }
        assertTrue(samsung.codes.containsKey("power"))
    }
}
