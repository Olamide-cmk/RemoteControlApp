package com.deboss.remotecontrol.data

/**
 * Modèles représentant la base de codes infrarouges (assets/ir_codes.json).
 * À terme, cette base devrait venir d'un vrai service (ex: base communautaire IRDB)
 * plutôt que d'un fichier statique embarqué, pour couvrir un maximum de modèles.
 */
data class IrCodeDatabase(
    val brands: List<IrBrand>
)

data class IrBrand(
    val brand: String,
    val deviceType: String,
    val codes: Map<String, IrCode>
)

data class IrCode(
    val frequencyHz: Int,
    val pattern: IntArray,
    /** Nombre de fois qu'il faut renvoyer ce code pour être fiable (ex: Sony en demande plusieurs). */
    val repeatCount: Int = 1
)
