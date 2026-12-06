package com.examplee.pantallas

import android.content.Intent
import android.graphics.Color
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.examplee.pantallas.model.Libro
import com.examplee.pantallas.model.LibroResponse
import com.examplee.pantallas.network.RetrofitClient
import com.examplee.pantallas.R
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class HomeActivity : AppCompatActivity(), SensorEventListener {

    private lateinit var tvResultado: TextView
    private lateinit var contenedorRecomendaciones: LinearLayout
    private lateinit var contenedorContinuar: LinearLayout
    private lateinit var bottomNavigation: BottomNavigationView
    private lateinit var btnComedia: Button
    private lateinit var btnTerror: Button
    private lateinit var btnRomance: Button

    // Contenedores y vistas que cambian de color según la luz ambiental
    private var contenedorPrincipal: View? = null
    private var scrollPrincipal: ScrollView? = null
    private var contenedorContenidoHome: LinearLayout? = null
    private var tvTituloGeneros: TextView? = null
    private var tvTituloRecomendaciones: TextView? = null
    private var tvTituloContinuar: TextView? = null
    private var imgLogo: ImageView? = null
    private var imgPerfil: ImageView? = null

    // Objetos para el sensor de luz ambiental
    private var sensorManager: SensorManager? = null
    private var sensorLuz: Sensor? = null

    private lateinit var auth: FirebaseAuth
    private lateinit var credentialManager: CredentialManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_home)

        // Conectar vistas del XML
        contenedorPrincipal = findViewById(R.id.main)
        scrollPrincipal = findViewById(R.id.scrollHome)
        contenedorContenidoHome = findViewById(R.id.contenedorContenidoHome)
        bottomNavigation = findViewById(R.id.bottomNavigation)
        tvResultado = findViewById(R.id.tvResultado)
        contenedorRecomendaciones = findViewById(R.id.contenedorRecomendaciones)
        contenedorContinuar = findViewById(R.id.contenedorContinuar)

        // Conectar títulos e íconos para adaptar su color según el sensor
        tvTituloGeneros = findViewById(R.id.tvTituloGeneros)
        tvTituloRecomendaciones = findViewById(R.id.tvTituloRecomendaciones)
        tvTituloContinuar = findViewById(R.id.tvTituloContinuar)
        imgLogo = findViewById(R.id.imgLogo)
        imgPerfil = findViewById(R.id.imgPerfil)

        // Conectar botones de géneros
        btnComedia = findViewById(R.id.btnComedia)
        btnTerror = findViewById(R.id.btnTerror)
        btnRomance = findViewById(R.id.btnRomance)

        // Inicializar autenticación y gestor de credenciales
        auth = FirebaseAuth.getInstance()
        credentialManager = CredentialManager.create(this)

        // Inicializar administrador y sensor de luz ambiental
        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        sensorLuz = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)

        // Configurar el menú de navegación inferior
        menuNavegacion()

        // Cargar libros iniciales al abrir la actividad
        obtenerLibros("fiction")

        // Eventos de clic para los botones de categorías
        btnComedia.setOnClickListener { obtenerLibros("comedy") }
        btnTerror.setOnClickListener { obtenerLibros("horror") }
        btnRomance.setOnClickListener { obtenerLibros("romance") }

        // Configurar insets para diseño edge-to-edge de forma segura
        val vistaRaiz = contenedorPrincipal
        if (vistaRaiz != null) {
            ViewCompat.setOnApplyWindowInsetsListener(vistaRaiz) { v, insets ->
                val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
                v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0)
                insets
            }
        }
    }

    // Método para obtener libros desde la API (Open Library)
    private fun obtenerLibros(busqueda: String) {
        RetrofitClient.api.obtenerLibros(busqueda = busqueda, limite = 10).enqueue(object : Callback<LibroResponse> {
            override fun onResponse(call: Call<LibroResponse>, response: Response<LibroResponse>) {
                val libros = response.body()?.docs ?: emptyList()

                if (response.isSuccessful && libros.isNotEmpty()) {
                    tvResultado.visibility = View.GONE
                    mostrarLibros(libros, contenedorRecomendaciones)
                    mostrarLibros(libros.take(3), contenedorContinuar)
                } else {
                    tvResultado.visibility = View.VISIBLE
                    tvResultado.text = "No se encontraron libros"
                    Toast.makeText(this@HomeActivity, "No se encontraron libros", Toast.LENGTH_SHORT).show()
                }
            }

            override fun onFailure(call: Call<LibroResponse>, t: Throwable) {
                Toast.makeText(this@HomeActivity, "Error en el API: ${t.message}", Toast.LENGTH_LONG).show()
            }
        })
    }

    // Método para renderizar la lista de libros en el contenedor correspondiente
    private fun mostrarLibros(libros: List<Libro>, contenedor: LinearLayout) {
        contenedor.removeAllViews()

        for (libro in libros) {
            val vistaLibro = layoutInflater.inflate(R.layout.item_book, contenedor, false)

            val imgPortada = vistaLibro.findViewById<ImageView>(R.id.imgPortadaLibro)
            val tvNombreLibro = vistaLibro.findViewById<TextView>(R.id.tvNombreLibro)
            val tvNombreAutor = vistaLibro.findViewById<TextView>(R.id.tvNombreAutor)

            tvNombreLibro.text = libro.title ?: "Libro sin título"
            tvNombreAutor.text = libro.authorName?.joinToString(", ") ?: "Autor desconocido"

            Glide.with(this@HomeActivity)
                .load(libro.obtenerImagenGrande())
                .error(R.color.black)
                .into(imgPortada)

            vistaLibro.setOnClickListener {
                val intent = Intent(this@HomeActivity, DetailsActivity::class.java).apply {
                    putExtra("ID_LIBRO", libro.key ?: "")
                    putExtra("TITULO_LIBRO", libro.title ?: "Libro sin título")
                    putExtra("AUTOR_LIBRO", libro.authorName?.joinToString(", ") ?: "Desconocido")
                    putExtra("ANIO_LIBRO", libro.firstPublishYear ?: 0)
                    putExtra("IMAGEN_LIBRO", libro.obtenerImagenGrande())
                }
                startActivity(intent)
            }

            contenedor.addView(vistaLibro)
        }
    }

    // Método para la lógica del menú de navegación inferior
    private fun menuNavegacion() {
        bottomNavigation.selectedItemId = R.id.nav_inicio
        bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_inicio -> {
                    true
                }
                R.id.navFavoritos -> {
                    val intent = Intent(this, FavoritesActivity::class.java)
                    startActivity(intent)
                    true
                }
                R.id.nav_Salir -> {
                    cerrarSesionGoogle()
                    true
                }
                else -> false
            }
        }
    }

    // MÉTODO PARA CERRAR SESIÓN
    private fun cerrarSesionGoogle() {
        auth.signOut()

        lifecycleScope.launch {
            try {
                credentialManager.clearCredentialState(
                    ClearCredentialStateRequest()
                )
            } catch (e: Exception) {
                Toast.makeText(this@HomeActivity, "Error al cerrar sesión", Toast.LENGTH_SHORT).show()
            }

            val intent = Intent(this@HomeActivity, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            startActivity(intent)
        }
    }

    // Se ejecuta cuando cambia el nivel de luz ambiental
    override fun onSensorChanged(event: SensorEvent?) {
        // Verificar que el evento provenga del sensor de luz
        if (event?.sensor?.type == Sensor.TYPE_LIGHT) {
            // Leer iluminancia en lux
            val luz = event.values[0]

            // Aplicar modo oscuro cuando hay poca luz
            if (luz < 50f) {
                // Definir color de fondo oscuro
                val colorFondoOscuro = Color.parseColor("#121212")
                // Aplicar color oscuro a los contenedores
                contenedorPrincipal?.setBackgroundColor(colorFondoOscuro)
                scrollPrincipal?.setBackgroundColor(colorFondoOscuro)
                contenedorContenidoHome?.setBackgroundColor(colorFondoOscuro)

                // Cambiar color de textos a blanco para buen contraste
                tvResultado.setTextColor(Color.WHITE)
                tvTituloGeneros?.setTextColor(Color.WHITE)
                tvTituloRecomendaciones?.setTextColor(Color.WHITE)
                tvTituloContinuar?.setTextColor(Color.WHITE)

                // Cambiar color de íconos superiores a blanco
                imgLogo?.setColorFilter(Color.WHITE)
                imgPerfil?.setColorFilter(Color.WHITE)
            } else if (luz > 500f) {
                // Aplicar modo claro cuando hay mucha luz
                val colorFondoClaro = Color.WHITE
                // Aplicar color claro a los contenedores
                contenedorPrincipal?.setBackgroundColor(colorFondoClaro)
                scrollPrincipal?.setBackgroundColor(colorFondoClaro)
                contenedorContenidoHome?.setBackgroundColor(colorFondoClaro)

                // Cambiar color de textos a negro para buen contraste
                tvResultado.setTextColor(Color.BLACK)
                tvTituloGeneros?.setTextColor(Color.BLACK)
                tvTituloRecomendaciones?.setTextColor(Color.BLACK)
                tvTituloContinuar?.setTextColor(Color.BLACK)

                // Cambiar color de íconos superiores a negro
                imgLogo?.setColorFilter(Color.BLACK)
                imgPerfil?.setColorFilter(Color.BLACK)
            }
        }
    }

    // Método obligatorio de SensorEventListener
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // Sin cambios necesarios
    }

    // Registrar sensor al reanudar la actividad
    override fun onResume() {
        super.onResume()
        val sensorActual = sensorLuz
        if (sensorActual != null) {
            sensorManager?.registerListener(
                this,
                sensorActual,
                SensorManager.SENSOR_DELAY_NORMAL
            )
        }
    }

    // Liberar sensor al pausar la actividad
    override fun onPause() {
        super.onPause()
        sensorManager?.unregisterListener(this)
    }
}