package com.senabar.pos.data.local

import com.senabar.pos.data.local.entity.ProductEntity
import com.senabar.pos.data.local.entity.ProductStation
import java.util.UUID

/**
 * Curated SENA-BAR v1.2 catalog featuring authentic Kenyan beer brands, popular spirits & tots,
 * wines, Kenyan cocktails, soft drinks, Nyama Choma & grill specialties, Lake Victoria fish & mains,
 * and Kenyan bar bites & sides with realistic KES wholesale cost and bar/restaurant selling prices.
 */
object SenaBarCatalogSeed {

  const val CAT_KENYAN_BEERS = "Kenyan Beers"
  const val CAT_SPIRITS_TOTS = "Spirits & Tots"
  const val CAT_WINES_COCKTAILS = "Wines & Cocktails"
  const val CAT_SOFT_DRINKS = "Soft Drinks"
  const val CAT_NYAMA_CHOMA = "Nyama Choma & Grill"
  const val CAT_FISH_MAINS = "Fish & Mains"
  const val CAT_SIDES_BITES = "Sides & Bites"

  val CATEGORIES = listOf(
    CAT_KENYAN_BEERS,
    CAT_SPIRITS_TOTS,
    CAT_WINES_COCKTAILS,
    CAT_SOFT_DRINKS,
    CAT_NYAMA_CHOMA,
    CAT_FISH_MAINS,
    CAT_SIDES_BITES
  )

  val BAR_CATEGORIES = listOf(
    CAT_KENYAN_BEERS,
    CAT_SPIRITS_TOTS,
    CAT_WINES_COCKTAILS,
    CAT_SOFT_DRINKS
  )

  val KITCHEN_CATEGORIES = listOf(
    CAT_NYAMA_CHOMA,
    CAT_FISH_MAINS,
    CAT_SIDES_BITES
  )

  val UNITS = listOf(
    "500ml Bottle",
    "330ml Bottle",
    "330ml Can",
    "300ml Bottle",
    "250ml Bottle",
    "350ml Bottle",
    "750ml Bottle",
    "Tot 30ml",
    "Mug 500ml",
    "Glass",
    "1L Pack",
    "1L Bottle",
    "1 Kg",
    "Half Kg",
    "Full",
    "Half",
    "Plate",
    "Platter",
    "Bowl",
    "Pair",
    "6 Pcs",
    "Pot"
  )

  val BUSINESS_TYPES = listOf(
    "Bar & Grill",
    "Lounge & Club",
    "Sports Bar",
    "Pub & Restaurant",
    "Hotel Bar"
  )

  val DEFAULT_TABLES_AND_TABS = listOf(
    "Bar Counter",
    "Table 1",
    "Table 2",
    "Table 3",
    "Table 4",
    "Table 5",
    "Table 6",
    "Table 7",
    "Table 8",
    "Table 9",
    "Table 10",
    "Table 11",
    "Table 12",
    "VIP 1",
    "VIP 2",
    "Takeaway"
  )

  fun defaultStationForCategory(category: String): String =
    if (category in KITCHEN_CATEGORIES) ProductStation.KITCHEN else ProductStation.BAR

  fun starterProducts(nowMillis: Long): List<ProductEntity> = listOf(
    // ==================== KENYAN & LOCAL BEERS (BAR) ====================
    barItem("BER-TSK-500", "Tusker Lager 500ml", CAT_KENYAN_BEERS, "500ml Bottle", 205.0, 300.0, 144.0, 24.0, nowMillis),
    barItem("BER-TSL-330", "Tusker Lite 330ml", CAT_KENYAN_BEERS, "330ml Bottle", 210.0, 320.0, 96.0, 24.0, nowMillis),
    barItem("BER-TSM-330", "Tusker Malt 330ml", CAT_KENYAN_BEERS, "330ml Bottle", 220.0, 330.0, 96.0, 24.0, nowMillis),
    barItem("BER-TSC-500", "Tusker Cider 500ml", CAT_KENYAN_BEERS, "500ml Bottle", 225.0, 340.0, 72.0, 18.0, nowMillis),
    barItem("BER-WCP-500", "White Cap Lager 500ml", CAT_KENYAN_BEERS, "500ml Bottle", 215.0, 320.0, 96.0, 24.0, nowMillis),
    barItem("BER-WCC-330", "White Cap Crisp 330ml", CAT_KENYAN_BEERS, "330ml Bottle", 220.0, 330.0, 72.0, 18.0, nowMillis),
    barItem("BER-BLZ-500", "Balozi Lager 500ml", CAT_KENYAN_BEERS, "500ml Bottle", 195.0, 280.0, 120.0, 24.0, nowMillis),
    barItem("BER-PLS-500", "Pilsner Lager 500ml", CAT_KENYAN_BEERS, "500ml Bottle", 200.0, 290.0, 96.0, 24.0, nowMillis),
    barItem("BER-GNS-500", "Guinness Foreign Extra Stout 500ml", CAT_KENYAN_BEERS, "500ml Bottle", 225.0, 350.0, 96.0, 24.0, nowMillis),
    barItem("BER-GNM-330", "Guinness Smooth 330ml", CAT_KENYAN_BEERS, "330ml Bottle", 210.0, 320.0, 72.0, 18.0, nowMillis),
    barItem("BER-SNK-500", "Senator Keg (Mug 500ml)", CAT_KENYAN_BEERS, "Mug 500ml", 55.0, 100.0, 200.0, 40.0, nowMillis),
    barItem("BER-MNY-330", "Manyatta Cider 330ml", CAT_KENYAN_BEERS, "330ml Bottle", 220.0, 350.0, 48.0, 12.0, nowMillis),
    barItem("BER-SNP-330", "Snapp Apple 330ml", CAT_KENYAN_BEERS, "330ml Bottle", 215.0, 330.0, 72.0, 18.0, nowMillis),
    barItem("BER-SVN-330", "Savanna Dry 330ml", CAT_KENYAN_BEERS, "330ml Bottle", 265.0, 400.0, 72.0, 18.0, nowMillis),
    barItem("BER-HNK-330", "Heineken 330ml", CAT_KENYAN_BEERS, "330ml Bottle", 260.0, 400.0, 72.0, 18.0, nowMillis),
    barItem("BER-DSP-330", "Desperados 330ml", CAT_KENYAN_BEERS, "330ml Bottle", 275.0, 420.0, 48.0, 12.0, nowMillis),

    // ==================== SPIRITS, WHISKIES & TOTS (BAR) ====================
    barItem("SPR-CHR-250", "Chrome Vodka 250ml", CAT_SPIRITS_TOTS, "250ml Bottle", 240.0, 380.0, 60.0, 12.0, nowMillis),
    barItem("SPR-CHR-750", "Chrome Vodka 750ml", CAT_SPIRITS_TOTS, "750ml Bottle", 720.0, 1100.0, 30.0, 6.0, nowMillis),
    barItem("SPR-KCN-250", "Kenya Cane Smooth 250ml", CAT_SPIRITS_TOTS, "250ml Bottle", 250.0, 400.0, 60.0, 12.0, nowMillis),
    barItem("SPR-KCN-750", "Kenya Cane Smooth 750ml", CAT_SPIRITS_TOTS, "750ml Bottle", 750.0, 1150.0, 30.0, 6.0, nowMillis),
    barItem("SPR-GLB-350", "Gilbey's Gin 350ml", CAT_SPIRITS_TOTS, "350ml Bottle", 620.0, 950.0, 36.0, 8.0, nowMillis),
    barItem("SPR-GLB-750", "Gilbey's Gin 750ml", CAT_SPIRITS_TOTS, "750ml Bottle", 1350.0, 2000.0, 24.0, 6.0, nowMillis),
    barItem("SPR-KNY-500", "Konyagi 500ml", CAT_SPIRITS_TOTS, "500ml Bottle", 580.0, 900.0, 36.0, 8.0, nowMillis),
    barItem("SPR-SMR-750", "Smirnoff Red 750ml", CAT_SPIRITS_TOTS, "750ml Bottle", 1450.0, 2200.0, 24.0, 6.0, nowMillis),
    barItem("SPR-CPM-750", "Captain Morgan Spiced 750ml", CAT_SPIRITS_TOTS, "750ml Bottle", 1650.0, 2500.0, 20.0, 5.0, nowMillis),
    barItem("SPR-JMS-TOT", "Jameson Irish Whiskey (Tot)", CAT_SPIRITS_TOTS, "Tot 30ml", 140.0, 300.0, 100.0, 20.0, nowMillis),
    barItem("SPR-JMS-750", "Jameson Irish Whiskey 750ml", CAT_SPIRITS_TOTS, "750ml Bottle", 2950.0, 4500.0, 18.0, 4.0, nowMillis),
    barItem("SPR-JWB-TOT", "Johnnie Walker Black Label (Tot)", CAT_SPIRITS_TOTS, "Tot 30ml", 170.0, 350.0, 100.0, 20.0, nowMillis),
    barItem("SPR-JWB-750", "Johnnie Walker Black Label 750ml", CAT_SPIRITS_TOTS, "750ml Bottle", 3600.0, 5500.0, 15.0, 4.0, nowMillis),
    barItem("SPR-JDN-TOT", "Jack Daniel's Old No.7 (Tot)", CAT_SPIRITS_TOTS, "Tot 30ml", 170.0, 350.0, 80.0, 15.0, nowMillis),
    barItem("SPR-JDN-750", "Jack Daniel's Old No.7 750ml", CAT_SPIRITS_TOTS, "750ml Bottle", 3650.0, 5600.0, 12.0, 3.0, nowMillis),
    barItem("SPR-HNS-TOT", "Hennessy VS Cognac (Tot)", CAT_SPIRITS_TOTS, "Tot 30ml", 260.0, 550.0, 60.0, 12.0, nowMillis),
    barItem("SPR-AMR-TOT", "Amarula Cream (Tot)", CAT_SPIRITS_TOTS, "Tot 30ml", 120.0, 250.0, 80.0, 15.0, nowMillis),
    barItem("SPR-AMR-750", "Amarula Cream 750ml", CAT_SPIRITS_TOTS, "750ml Bottle", 2150.0, 3400.0, 15.0, 4.0, nowMillis),

    // ==================== WINES & COCKTAILS (BAR) ====================
    barItem("WIN-4CR-GLS", "Four Cousins Sweet Red (Glass)", CAT_WINES_COCKTAILS, "Glass", 190.0, 380.0, 60.0, 12.0, nowMillis),
    barItem("WIN-4CR-750", "Four Cousins Sweet Red 750ml", CAT_WINES_COCKTAILS, "750ml Bottle", 1100.0, 1800.0, 24.0, 6.0, nowMillis),
    barItem("WIN-4CW-750", "Four Cousins Sweet White 750ml", CAT_WINES_COCKTAILS, "750ml Bottle", 1100.0, 1800.0, 24.0, 6.0, nowMillis),
    barItem("WIN-RBT-750", "Robertson Winery Natural Sweet 750ml", CAT_WINES_COCKTAILS, "750ml Bottle", 1150.0, 1900.0, 18.0, 4.0, nowMillis),
    barItem("CKT-DAW-GLS", "Dawa Cocktail (Kenyan Classic)", CAT_WINES_COCKTAILS, "Glass", 220.0, 650.0, 50.0, 10.0, nowMillis),
    barItem("CKT-PMJ-GLS", "Passion Mojito", CAT_WINES_COCKTAILS, "Glass", 240.0, 700.0, 50.0, 10.0, nowMillis),

    // ==================== SOFT DRINKS & MIXERS (BAR) ====================
    barItem("SFT-COK-300", "Coca-Cola 300ml", CAT_SOFT_DRINKS, "300ml Bottle", 45.0, 100.0, 120.0, 24.0, nowMillis),
    barItem("SFT-FNT-300", "Fanta Orange 300ml", CAT_SOFT_DRINKS, "300ml Bottle", 45.0, 100.0, 96.0, 24.0, nowMillis),
    barItem("SFT-SPR-300", "Sprite 300ml", CAT_SOFT_DRINKS, "300ml Bottle", 45.0, 100.0, 96.0, 24.0, nowMillis),
    barItem("SFT-STN-300", "Stoney Tangawizi 300ml", CAT_SOFT_DRINKS, "300ml Bottle", 45.0, 100.0, 96.0, 24.0, nowMillis),
    barItem("SFT-DLM-1L", "Del Monte Juice 1L", CAT_SOFT_DRINKS, "1L Pack", 230.0, 400.0, 36.0, 8.0, nowMillis),
    barItem("SFT-RDB-250", "Red Bull Energy 250ml", CAT_SOFT_DRINKS, "330ml Can", 190.0, 350.0, 72.0, 16.0, nowMillis),
    barItem("SFT-KRG-500", "Keringet Still Water 500ml", CAT_SOFT_DRINKS, "500ml Bottle", 45.0, 100.0, 144.0, 24.0, nowMillis),
    barItem("SFT-KRG-1L", "Keringet Still Water 1L", CAT_SOFT_DRINKS, "1L Bottle", 80.0, 180.0, 96.0, 20.0, nowMillis),
    barItem("SFT-TNC-300", "Schweppes Tonic Water 300ml", CAT_SOFT_DRINKS, "300ml Bottle", 55.0, 120.0, 96.0, 24.0, nowMillis),

    // ==================== NYAMA CHOMA & GRILL (KITCHEN) ====================
    kitchenItem("CHM-MBZ-1KG", "Mbuzi Choma (1 Kg)", CAT_NYAMA_CHOMA, "1 Kg", 780.0, 1300.0, 30.0, 6.0, nowMillis),
    kitchenItem("CHM-MBZ-HLF", "Mbuzi Choma (Half Kg)", CAT_NYAMA_CHOMA, "Half Kg", 400.0, 700.0, 40.0, 8.0, nowMillis),
    kitchenItem("CHM-BEF-1KG", "Beef Choma (1 Kg)", CAT_NYAMA_CHOMA, "1 Kg", 680.0, 1150.0, 30.0, 6.0, nowMillis),
    kitchenItem("CHM-BEF-HLF", "Beef Choma (Half Kg)", CAT_NYAMA_CHOMA, "Half Kg", 350.0, 600.0, 40.0, 8.0, nowMillis),
    kitchenItem("CHM-PRK-1KG", "Pork Choma / Wet Fry (1 Kg)", CAT_NYAMA_CHOMA, "1 Kg", 680.0, 1200.0, 25.0, 5.0, nowMillis),
    kitchenItem("CHM-PRK-HLF", "Pork Choma / Wet Fry (Half Kg)", CAT_NYAMA_CHOMA, "Half Kg", 360.0, 650.0, 35.0, 8.0, nowMillis),
    kitchenItem("CHM-KKK-FUL", "Kuku Kienyeji (Full)", CAT_NYAMA_CHOMA, "Full", 950.0, 1600.0, 20.0, 4.0, nowMillis),
    kitchenItem("CHM-KKK-HLF", "Kuku Kienyeji (Half)", CAT_NYAMA_CHOMA, "Half", 500.0, 850.0, 30.0, 6.0, nowMillis),
    kitchenItem("CHM-PLT-MIX", "Choma Mixed Platter (Mbuzi, Kuku, Sausages, Chips, Ugali & Kachumbari)", CAT_NYAMA_CHOMA, "Platter", 1850.0, 3200.0, 15.0, 3.0, nowMillis),
    kitchenItem("CHM-WNG-6PC", "BBQ Chicken Wings (6 pcs)", CAT_NYAMA_CHOMA, "6 Pcs", 360.0, 700.0, 35.0, 8.0, nowMillis),
    kitchenItem("CHM-MBW-1KG", "Mbuzi Wet Fry (1 Kg)", CAT_NYAMA_CHOMA, "1 Kg", 820.0, 1400.0, 25.0, 5.0, nowMillis),
    kitchenItem("CHM-MBD-HLF", "Mbuzi Dry Fry (Half Kg)", CAT_NYAMA_CHOMA, "Half Kg", 420.0, 750.0, 30.0, 6.0, nowMillis),

    // ==================== FISH & MAINS (KITCHEN) ====================
    kitchenItem("FSH-TLP-FRY", "Whole Tilapia Fry (Lake Victoria Style)", CAT_FISH_MAINS, "Plate", 520.0, 950.0, 25.0, 5.0, nowMillis),
    kitchenItem("FSH-TLP-WET", "Tilapia Wet Fry (Coconut / Curry)", CAT_FISH_MAINS, "Plate", 580.0, 1100.0, 20.0, 5.0, nowMillis),
    kitchenItem("MAN-BFS-UGL", "Beef Stew & Ugali", CAT_FISH_MAINS, "Plate", 260.0, 500.0, 40.0, 8.0, nowMillis),
    kitchenItem("MAN-MTB-UGL", "Matumbo Fry & Ugali", CAT_FISH_MAINS, "Plate", 210.0, 420.0, 35.0, 8.0, nowMillis),
    kitchenItem("MAN-LVR-CHP", "Liver Fry & Chapati", CAT_FISH_MAINS, "Plate", 270.0, 520.0, 30.0, 6.0, nowMillis),
    kitchenItem("MAN-CHK-MKM", "Pan-Fried Chicken & Mukimo", CAT_FISH_MAINS, "Plate", 380.0, 750.0, 30.0, 6.0, nowMillis),
    kitchenItem("MAN-PLU-BEF", "Pilau Beef with Kachumbari", CAT_FISH_MAINS, "Plate", 250.0, 480.0, 40.0, 8.0, nowMillis),

    // ==================== SIDES, STARTERS & BAR BITES (KITCHEN) ====================
    kitchenItem("SID-UGL-PLN", "Ugali Plain", CAT_SIDES_BITES, "Plate", 40.0, 100.0, 80.0, 15.0, nowMillis),
    kitchenItem("SID-UGL-BRN", "Ugali Brown (Wimbi)", CAT_SIDES_BITES, "Plate", 55.0, 130.0, 50.0, 10.0, nowMillis),
    kitchenItem("SID-CHP-2PC", "Chapati (Pair)", CAT_SIDES_BITES, "Pair", 50.0, 120.0, 80.0, 15.0, nowMillis),
    kitchenItem("SID-CHP-PLN", "Chips Plain", CAT_SIDES_BITES, "Plate", 90.0, 220.0, 70.0, 15.0, nowMillis),
    kitchenItem("SID-CHP-MSL", "Chips Masala", CAT_SIDES_BITES, "Plate", 130.0, 320.0, 60.0, 12.0, nowMillis),
    kitchenItem("SID-MKM-PLT", "Mukimo", CAT_SIDES_BITES, "Plate", 80.0, 200.0, 50.0, 10.0, nowMillis),
    kitchenItem("SID-SKM-MNG", "Sukuma Wiki / Managu", CAT_SIDES_BITES, "Bowl", 50.0, 150.0, 60.0, 12.0, nowMillis),
    kitchenItem("SID-KCH-BWL", "Kachumbari Bowl", CAT_SIDES_BITES, "Bowl", 45.0, 120.0, 70.0, 15.0, nowMillis),
    kitchenItem("BIT-SMS-2PC", "Beef Samosas (Pair)", CAT_SIDES_BITES, "Pair", 70.0, 160.0, 80.0, 15.0, nowMillis),
    kitchenItem("BIT-SMK-2PC", "Smokies Pasua (Pair)", CAT_SIDES_BITES, "Pair", 60.0, 150.0, 80.0, 15.0, nowMillis),
    kitchenItem("BIT-MTR-PLT", "Mutura Platter", CAT_SIDES_BITES, "Platter", 180.0, 400.0, 40.0, 8.0, nowMillis),
    kitchenItem("BIT-BHJ-PLT", "Bhajia", CAT_SIDES_BITES, "Plate", 100.0, 250.0, 50.0, 10.0, nowMillis),
    kitchenItem("BIT-CSG-2PC", "Chicken Sausages (Pair)", CAT_SIDES_BITES, "Pair", 95.0, 220.0, 60.0, 12.0, nowMillis)
  )

  private fun barItem(
    sku: String,
    name: String,
    category: String,
    unit: String,
    buyingPriceKes: Double,
    sellingPriceKes: Double,
    stockQty: Double,
    lowStockThreshold: Double,
    nowMillis: Long
  ): ProductEntity = ProductEntity(
    id = UUID.randomUUID().toString(),
    sku = sku,
    name = name,
    category = category,
    station = ProductStation.BAR,
    unit = unit,
    buyingPriceKes = buyingPriceKes,
    sellingPriceKes = sellingPriceKes,
    stockQty = stockQty,
    lowStockThreshold = lowStockThreshold,
    isAvailable = true,
    isActive = true,
    updatedAt = nowMillis
  )

  private fun kitchenItem(
    sku: String,
    name: String,
    category: String,
    unit: String,
    buyingPriceKes: Double,
    sellingPriceKes: Double,
    stockQty: Double,
    lowStockThreshold: Double,
    nowMillis: Long
  ): ProductEntity = ProductEntity(
    id = UUID.randomUUID().toString(),
    sku = sku,
    name = name,
    category = category,
    station = ProductStation.KITCHEN,
    unit = unit,
    buyingPriceKes = buyingPriceKes,
    sellingPriceKes = sellingPriceKes,
    stockQty = stockQty,
    lowStockThreshold = lowStockThreshold,
    isAvailable = true,
    isActive = true,
    updatedAt = nowMillis
  )
}
