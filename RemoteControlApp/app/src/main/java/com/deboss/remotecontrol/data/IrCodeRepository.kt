package com.deboss.remotecontrol.data

import android.content.Context
import com.google.gson.Gson

/**
 * Charge la base de codes IR depuis assets/ir_codes.json et propose des
 * méthodes simples pour retrouver la liste des marques et les codes d'une marque.
 */
class IrCodeRepository(private val context: Context) {

    private val database: IrCodeDatabase by lazy {
        val json = context.assets.open("ir_codes.json").bufferedReader().use { it.readText() }
        Gson().fromJson(json, IrCodeDatabase::class.java)
    }

    fun getAllBrands(): List<IrBrand> = database.brands

    fun findBrand(brandName: String): IrBrand? =
        database.brands.firstOrNull { it.brand.equals(brandName, ignoreCase = true) }

    /** Essaie de retrouver une marque à partir d'un texte libre (ex: texte lu par l'OCR de la caméra). */
    fun guessBrandFromText(recognizedText: String): IrBrand? =
        database.brands.firstOrNull { recognizedText.contains(it.brand, ignoreCase = true) }
}
