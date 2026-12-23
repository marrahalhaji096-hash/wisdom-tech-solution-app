package com.wisdomtechsolutions.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.ui.res.painterResource
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.io.OutputStreamWriter

private val Navy = Color(0xFF081B55)
private val Blue = Color(0xFF0866D8)
private val Ink = Color(0xFF172033)
private val Pale = Color(0xFFF3F7FC)
private const val API_BASE_URL = "https://YOUR_API_DOMAIN/api"

data class ServiceItem(val name: String, val description: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { WisdomTechApp() }
    }
}

private fun apiRequest(path: String, method: String = "GET", body: JSONObject? = null): JSONObject {
    val connection = (URL("$API_BASE_URL$path").openConnection() as HttpURLConnection)
    connection.requestMethod = method
    connection.connectTimeout = 12000
    connection.readTimeout = 12000
    connection.setRequestProperty("Accept", "application/json")
    if (body != null) {
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json")
        OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { it.write(body.toString()) }
    }
    val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
    val result = stream.bufferedReader().use { it.readText() }
    connection.disconnect()
    return JSONObject(result)
}

@Composable
fun WisdomTechApp() {
    var selected by remember { mutableStateOf("Home") }
    var services by remember { mutableStateOf(defaultServices()) }
    var notice by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        scope.launch {
            try {
                val response = apiRequest("/services")
                val array = response.optJSONArray("services") ?: JSONArray()
                if (array.length() > 0) {
                    services = (0 until array.length()).map {
                        val item = array.getJSONObject(it)
                        ServiceItem(item.optString("name"), item.optString("description"))
                    }
                }
            } catch (_: Exception) { /* The app still shows its built-in service catalogue offline. */ }
        }
    }

    MaterialTheme(colorScheme = lightColorScheme(primary = Blue, secondary = Navy, background = Pale)) {
        Scaffold(
            containerColor = Pale,
            bottomBar = {
                NavigationBar(containerColor = Color.White) {
                    listOf("Home", "Services", "Request", "Contact").forEach { page ->
                        val icon = when (page) {
                            "Home" -> Icons.Default.Home
                            "Services" -> Icons.Default.Apps
                            "Request" -> Icons.Default.Assignment
                            else -> Icons.Default.Call
                        }
                        NavigationBarItem(
                            selected = selected == page,
                            onClick = { selected = page },
                            icon = { Icon(icon, contentDescription = page) },
                            label = { Text(page) }
                        )
                    }
                }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                when (selected) {
                    "Home" -> HomeScreen(
                        onServices = { selected = "Services" },
                        onRequest = { selected = "Request" }
                    )
                    "Services" -> ServicesScreen(services)
                    "Request" -> RequestScreen(
                        onSubmit = { fields ->
                            scope.launch {
                                notice = "Sending your request..."
                                try {
                                    val response = apiRequest("/requests", "POST", fields)
                                    notice = response.optString("message", "Your request has been submitted.")
                                } catch (_: Exception) {
                                    notice = "Unable to connect right now. Please try again or contact us by phone."
                                }
                            }
                        },
                        notice = notice
                    )
                    else -> ContactScreen()
                }
            }
        }
    }
}

@Composable
fun TopBrand() {
    Row(
        Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        androidx.compose.foundation.Image(
            painter = painterResource(id = R.drawable.wisdom_tech_logo),
            contentDescription = "Wisdom Tech Solutions logo",
            modifier = Modifier.size(66.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column {
            Text("WISDOM", color = Navy, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
            Text("TECH SOLUTIONS", color = Color(0xFF343A46), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.5.sp)
            Text("INNOVATE  •  SOLVE  •  EMPOWER", color = Blue, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        }
    }
}

@Composable
fun HomeScreen(onServices: () -> Unit, onRequest: () -> Unit) {
    LazyColumn {
        item {
            TopBrand()
            Column(Modifier.fillMaxWidth().background(Navy).padding(24.dp)) {
                Text("INNOVATE • SOLVE • EMPOWER", color = Color(0xFFBBD8FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                Text("Technology that moves your ideas forward.", color = Color.White, fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(12.dp))
                Text("We design websites, build mobile apps and create practical digital solutions for businesses and organisations.", color = Color(0xFFE0ECFF), fontSize = 15.sp)
                Spacer(Modifier.height(22.dp))
                Button(onClick = onRequest, colors = ButtonDefaults.buttonColors(containerColor = Blue)) { Text("Request a Service") }
                TextButton(onClick = onServices) { Text("Explore Our Services  →", color = Color.White) }
            }
        }
        item {
            Column(Modifier.padding(20.dp)) {
                Text("What we do", color = Navy, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text("Digital services for real-world needs.", color = Color.Gray)
                Spacer(Modifier.height(12.dp))
                val highlights = listOf("Website Design & Development", "Mobile App Development", "Graphics Design & Branding")
                highlights.forEach { ServiceTile(ServiceItem(it, "Talk to our team about a solution for your needs.")) }
                Spacer(Modifier.height(12.dp))
                Button(onClick = onServices, modifier = Modifier.fillMaxWidth()) { Text("View All Services") }
            }
        }
    }
}

@Composable
fun ServicesScreen(services: List<ServiceItem>) {
    Column {
        TopBrand()
        LazyColumn(contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text("Our Services", color = Navy, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                Text("Choose a service to learn how we can help.", color = Color.Gray)
                Spacer(Modifier.height(8.dp))
            }
            items(services) { ServiceTile(it) }
        }
    }
}

@Composable
fun ServiceTile(service: ServiceItem) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp), elevation = CardDefaults.cardElevation(2.dp)) {
        Row(Modifier.fillMaxWidth().padding(17.dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.size(42.dp).background(Color(0xFFEAF3FF), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Blue)
            }
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text(service.name, color = Navy, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(4.dp))
                Text(service.description, color = Color(0xFF647084), fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun RequestScreen(onSubmit: (JSONObject) -> Unit, notice: String) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var service by remember { mutableStateOf("Website Design and Development") }
    var details by remember { mutableStateOf("") }
    val options = defaultServices().map { it.name }
    Column {
        TopBrand()
        LazyColumn(contentPadding = PaddingValues(20.dp)) {
            item {
                Text("Request a Service", color = Navy, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                Text("Share a few details and our team will get back to you.", color = Color.Gray)
                Spacer(Modifier.height(15.dp))
                if (notice.isNotBlank()) {
                    Text(notice, color = Blue, modifier = Modifier.fillMaxWidth().background(Color(0xFFEAF3FF), RoundedCornerShape(10.dp)).padding(12.dp))
                    Spacer(Modifier.height(10.dp))
                }
                FormField("Full name", name, { name = it })
                FormField("Email address", email, { email = it }, KeyboardType.Email)
                FormField("Phone number", phone, { phone = it }, KeyboardType.Phone)
                Text("Service required", color = Navy, fontWeight = FontWeight.SemiBold)
                var expanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                    OutlinedTextField(value = service, onValueChange = {}, readOnly = true, modifier = Modifier.menuAnchor().fillMaxWidth(), trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) })
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        options.forEach { option -> DropdownMenuItem(text = { Text(option) }, onClick = { service = option; expanded = false }) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                FormField("Project details", details, { details = it }, multiline = true)
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        val payload = JSONObject().put("name", name).put("email", email).put("phone", phone).put("service", service).put("details", details)
                        onSubmit(payload)
                    },
                    enabled = name.isNotBlank() && email.contains("@") && details.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Submit Request") }
                Spacer(Modifier.height(18.dp))
                Text("Submitting a request does not create a contract. We will contact you to discuss scope, timing and pricing.", color = Color.Gray, fontSize = 11.sp)
            }
        }
    }
}

@Composable
fun FormField(label: String, value: String, onChange: (String) -> Unit, keyboard: KeyboardType = KeyboardType.Text, multiline: Boolean = false) {
    Column(Modifier.padding(bottom = 10.dp)) {
        Text(label, color = Navy, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(
            value = value, onValueChange = onChange, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = keyboard),
            minLines = if (multiline) 4 else 1,
            maxLines = if (multiline) 6 else 1,
            shape = RoundedCornerShape(12.dp)
        )
    }
}

@Composable
fun ContactScreen() {
    Column {
        TopBrand()
        Column(Modifier.padding(22.dp)) {
            Text("Contact Us", color = Navy, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Text("We would be happy to discuss your next project.", color = Color.Gray)
            Spacer(Modifier.height(18.dp))
            ContactCard("Call or WhatsApp", "+232 75 505 885", "+232 31 766 623")
            ContactCard("Email", "alhajiwisdommoriba@gmail.com", "We welcome project enquiries.")
            ContactCard("Business", "Wisdom Tech Solutions", "INNOVATE • SOLVE • EMPOWER")
        }
    }
}

@Composable
fun ContactCard(title: String, line1: String, line2: String) {
    Card(Modifier.fillMaxWidth().padding(bottom = 12.dp), colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(15.dp)) {
        Column(Modifier.padding(18.dp)) {
            Text(title, color = Blue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(line1, color = Navy, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(line2, color = Color.Gray, fontSize = 13.sp)
        }
    }
}

fun defaultServices() = listOf(
    ServiceItem("Website Design and Development", "Professional, responsive websites for businesses, schools, organisations and personal brands."),
    ServiceItem("Android and iOS App Development", "Mobile applications designed around your customers and business processes."),
    ServiceItem("Custom Software Development", "Purpose-built systems for records, operations, reporting and workflows."),
    ServiceItem("E-commerce Website Development", "Online stores with product catalogues, ordering and customer-friendly shopping."),
    ServiceItem("Graphics Design and Branding", "Logos, brand identity, promotional materials and digital designs."),
    ServiceItem("UI/UX Design", "Clear interfaces and user journeys designed around the people using them."),
    ServiceItem("Database Design and Management", "Structured data solutions, database setup, maintenance and reporting."),
    ServiceItem("Domain Registration and Web Hosting", "Help choosing domains, hosting, business email and website deployment."),
    ServiceItem("IT Consultancy and Technical Support", "Technology advice, setup, troubleshooting and practical IT support."),
    ServiceItem("Website Maintenance and Security", "Updates, backups, monitoring and routine website care."),
    ServiceItem("Computer Networking", "Network planning, setup, connectivity and maintenance.")
)
