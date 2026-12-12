package com.tilscan.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.abs

data class Product(
    val barcode: String,
    val name: String,
    val emoji: String,
    val pricePence: Int,
    val fact: String,
    val brand: String? = null,
    val country: String? = null,
    val healthGrade: String? = null,
)

private data class Kind(val words: List<String>, val emoji: String, val fact: String)

private val kinds = listOf(
    Kind(listOf("chocolate", "cocoa"), "🍫", "Chocolate is made from beans that grow in pods on cacao trees!"),
    Kind(listOf("biscuit", "cookie"), "🍪", "People in the UK dunk billions of biscuits in tea every year!"),
    Kind(listOf("crisp", "chips"), "🥔", "Crisps are made from thin slices of potato, fried until crunchy!"),
    Kind(listOf("ice cream"), "🍦", "It takes about 50 licks to finish a scoop of ice cream!"),
    Kind(listOf("cheese"), "🧀", "Some cheeses have holes because of tiny bubbles made by bacteria!"),
    Kind(listOf("yogurt", "yoghurt"), "🥛", "Yoghurt is milk that friendly bacteria have made thick and tangy!"),
    Kind(listOf("milk", "dairies", "dairy"), "🥛", "A cow can make about 30 litres of milk every day!"),
    Kind(listOf("egg"), "🥚", "A hen lays about one egg every day!"),
    Kind(listOf("bread", "loaf"), "🍞", "Bread rises because tiny yeast make bubbles of gas!"),
    Kind(listOf("cereal", "porridge", "oat"), "🥣", "Oats are a kind of grass seed!"),
    Kind(listOf("pasta", "spaghetti"), "🍝", "There are more than 300 shapes of pasta!"),
    Kind(listOf("rice"), "🍚", "Rice grows in fields full of water, called paddies!"),
    Kind(listOf("bean"), "🫘", "Baked beans are not baked. They are cooked in a sauce!"),
    Kind(listOf("soup"), "🥫", "The first tin cans needed a hammer and chisel to open!"),
    Kind(listOf("ketchup", "tomato"), "🍅", "Tomatoes are a fruit, not a vegetable!"),
    Kind(listOf("banana"), "🍌", "Bananas are berries, but strawberries are not!"),
    Kind(listOf("apple"), "🍎", "Apples float in water because they are a quarter air!"),
    Kind(listOf("fruit"), "🍓", "Strawberries have about 200 seeds on the outside!"),
    Kind(listOf("vegetable", "carrot", "pea"), "🥕", "The first carrots were purple, not orange!"),
    Kind(listOf("juice"), "🧃", "It takes about 3 oranges to make one glass of orange juice!"),
    Kind(listOf("water"), "💧", "Most of your body is made of water!"),
    Kind(listOf("tea"), "🍵", "The UK drinks about 100 million cups of tea every day!"),
    Kind(listOf("coffee"), "☕", "Coffee beans are really the seeds of a cherry-like fruit!"),
    Kind(listOf("soda", "soft drink", "cola", "lemonade", "beverage"), "🥤", "The bubbles in fizzy drinks are a gas called carbon dioxide!"),
    Kind(listOf("sweet", "candy", "candies", "confectionery", "confectioneries", "gum"), "🍬", "Lollipops have been around for hundreds of years!"),
    Kind(listOf("pizza"), "🍕", "Pizza first came from Naples in Italy!"),
    Kind(listOf("chicken", "meat", "ham", "sausage"), "🍗", "Chickens are the closest living cousins of T. rex!"),
    Kind(listOf("fish", "tuna", "salmon"), "🐟", "Some fish can change colour to hide from danger!"),
    Kind(listOf("honey"), "🍯", "Honey never goes off. People found 3000 year old honey that was still good!"),
    Kind(listOf("pet", "dog", "cat"), "🐾", "Cats sleep for about 15 hours a day!"),
    Kind(listOf("toothpaste", "toothbrush", "dental"), "🪥", "Tooth enamel is the hardest thing in your whole body!"),
    Kind(listOf("soap", "shampoo", "shower", "bath"), "🧼", "Bubbles are round because a ball is the shape with the least skin!"),
    Kind(listOf("detergent", "cleaning", "cleaner", "washing", "bleach"), "🧽", "Sea sponges are real animals that live on the sea floor!"),
    Kind(listOf("battery", "batteries"), "🔋", "The first battery was made over 200 years ago from metal discs and salty paper!"),
)

/** True if [keyword] is in [text] as a whole word (a plural with s or es also counts). */
private fun hasWord(text: String, keyword: String) =
    Regex("\\b${Regex.escape(keyword)}(s|es)?\\b").containsMatchIn(text)

private val genericFacts = listOf(
    "The first barcode ever scanned in a shop was on a pack of chewing gum in 1974!",
    "Barcode scanners read the gaps between the black lines as well as the lines!",
    "There are about 40,000 different things in a big supermarket!",
    "The first shopping trolley was made from a folding chair with wheels!",
    "A barcode has a check number at the end, so the scanner knows it read it right!",
)

private val bookFacts = listOf(
    "Books have special barcodes that start with 978 or 979. That means 'Bookland'!",
    "The biggest library in the world has more than 170 million things in it!",
)

private val mysteryWords = listOf("Sparkly", "Giant", "Tiny", "Super", "Magic", "Wobbly", "Fluffy", "Shiny", "Secret", "Rainbow")
private val mysteryThings = listOf(
    "Teddy" to "🧸", "Rocket" to "🚀", "Unicorn Snacks" to "🦄", "Dinosaur Egg" to "🦖", "Crown" to "👑",
    "Robot" to "🤖", "Balloon" to "🎈", "Treasure Map" to "🗺️", "Cupcake" to "🧁", "Magic Wand" to "🪄",
)

private val cache = mutableMapOf<String, Product>()

/**
 * Lookup order: books go to Open Library. Everything else goes to the Open Facts
 * databases (food, beauty, pet food, products), then UPCitemdb. If nothing is found
 * or we are offline, we make up a fun item. Made-up items are not cached, so the
 * next scan tries the internet again.
 */
suspend fun lookUp(barcode: String): Product {
    cache[barcode]?.let { return it }
    val seed = abs(barcode.hashCode())
    val price = (seed % 48 + 1) * 10 - 1 // 9p to £4.79
    val country = countryOf(barcode)
    val isBook = barcode.startsWith("978") || barcode.startsWith("979")

    val found = if (isBook) fetchBook(barcode) else fetchOpenFacts(barcode) ?: fetchUpcItemDb(barcode)

    if (found == null) {
        if (isBook) return Product(barcode, "A Book!", "📚", price + 300, bookFacts[seed % bookFacts.size])
        val (thing, emoji) = mysteryThings[seed % mysteryThings.size]
        return Product(
            barcode, "${mysteryWords[(seed / 10) % mysteryWords.size]} $thing", emoji, price,
            genericFacts[seed % genericFacts.size], country = country,
        )
    }

    val product = if (isBook) {
        Product(barcode, found.name, "📚", price + 300, bookFacts[seed % bookFacts.size], found.brand)
    } else {
        val text = "${found.name} ${found.tags}".lowercase().replace(Regex("[^a-z]+"), " ")
        val kind = kinds.firstOrNull { k -> k.words.any { hasWord(text, it) } }
        Product(
            barcode, found.name, kind?.emoji ?: typeEmoji(found.type), price,
            kind?.fact ?: genericFacts[seed % genericFacts.size],
            found.brand, country, found.grade,
        )
    }
    cache[barcode] = product
    return product
}

private fun typeEmoji(type: String?) = when (type) {
    "beauty" -> "🧴"
    "petfood" -> "🐾"
    "product" -> "📦"
    else -> "🛒"
}

private data class Found(
    val name: String,
    val brand: String? = null,
    val tags: String = "",
    val grade: String? = null,
    val type: String? = null,
)

/** Open Food Facts with product_type=all also searches Open Beauty, Pet Food and Products Facts. */
private suspend fun fetchOpenFacts(barcode: String): Found? {
    val json = getJson(
        "https://world.openfoodfacts.org/api/v2/product/$barcode.json" +
            "?product_type=all&fields=product_name,brands,categories_tags,nutriscore_grade,product_type"
    ) ?: return null
    if (json.optInt("status") != 1) return null
    val p = json.getJSONObject("product")
    val name = p.optString("product_name").trim().ifEmpty { return null }
    return Found(
        name = name,
        brand = p.optString("brands").split(",").first().trim().ifEmpty { null },
        tags = p.optJSONArray("categories_tags")?.join(" ") ?: "",
        grade = p.optString("nutriscore_grade").takeIf { it in listOf("a", "b", "c", "d", "e") }?.uppercase(),
        type = p.optString("product_type").ifEmpty { null },
    )
}

/** Free trial endpoint: no key, about 100 lookups a day. Titles are long, so keep the part before the first comma. */
private suspend fun fetchUpcItemDb(barcode: String): Found? {
    val json = getJson("https://api.upcitemdb.com/prod/trial/lookup?upc=$barcode") ?: return null
    val item = json.optJSONArray("items")?.optJSONObject(0) ?: return null
    val name = item.optString("title").substringBefore(",").trim().ifEmpty { return null }
    return Found(
        name = name,
        brand = item.optString("brand").trim().ifEmpty { null },
        tags = item.optString("category"),
    )
}

private suspend fun fetchBook(isbn: String): Found? {
    val json = getJson("https://openlibrary.org/isbn/$isbn.json") ?: return null
    val title = json.optString("title").trim().ifEmpty { return null }
    return Found(name = title, brand = json.optJSONArray("publishers")?.optString(0)?.ifEmpty { null })
}

/** Returns null on any network error, timeout or non-200 answer. */
private suspend fun getJson(url: String): JSONObject? = withContext(Dispatchers.IO) {
    try {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 4000
        conn.readTimeout = 4000
        conn.setRequestProperty("User-Agent", "TilscanToyApp/1.0")
        conn.inputStream.bufferedReader().use { JSONObject(it.readText()) }
    } catch (e: Exception) {
        null
    }
}

/** The GS1 prefix says which country the company got its barcode from. */
private fun countryOf(barcode: String): String? {
    if (barcode.length < 8) return null
    val p = barcode.take(3).toIntOrNull() ?: return null
    return when (p) {
        in 0..139 -> "🇺🇸 USA"
        in 300..379 -> "🇫🇷 France"
        in 400..440 -> "🇩🇪 Germany"
        in 450..459, in 490..499 -> "🇯🇵 Japan"
        in 500..509 -> "🇬🇧 UK"
        539 -> "🇮🇪 Ireland"
        in 540..549 -> "🇧🇪 Belgium"
        in 570..579 -> "🇩🇰 Denmark"
        in 690..699 -> "🇨🇳 China"
        in 700..709 -> "🇳🇴 Norway"
        in 730..739 -> "🇸🇪 Sweden"
        in 760..769 -> "🇨🇭 Switzerland"
        in 800..839 -> "🇮🇹 Italy"
        in 840..849 -> "🇪🇸 Spain"
        in 870..879 -> "🇳🇱 Netherlands"
        in 930..939 -> "🇦🇺 Australia"
        in 940..949 -> "🇳🇿 New Zealand"
        else -> null
    }
}
