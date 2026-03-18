import java.net.HttpURLConnection
import java.net.URL

fun main() {
    val key = "49f54774eecb471b98f1afec04a2df6a"
    val url = "https://api.geoapify.com/v2/places?categories=tourism.attraction,tourism.sights,tourism.museum,leisure.park,natural.peak,historic&filter=circle:12.9716,77.5946,30000&limit=30&apiKey=$key"
    
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.requestMethod = "GET"
    
    val responseCode = connection.responseCode
    println("Response Code: $responseCode")
    
    if (responseCode == 200) {
        val responseText = connection.inputStream.bufferedReader().use { it.readText() }
        println("Response snippet: \${responseText.take(200)}")
    } else {
        println("Error snippet: \${connection.errorStream.bufferedReader().use { it.readText() }}")
    }
}
