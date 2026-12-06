package com.examplee.pantallas

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import androidx.lifecycle.lifecycleScope
import com.facebook.CallbackManager
import com.facebook.FacebookCallback
import com.facebook.FacebookException
import com.facebook.login.LoginManager
import com.facebook.login.LoginResult
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.auth.FacebookAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity(), SensorEventListener {

    // Declaración de los elementos de la pantalla
    private lateinit var etCorreo: EditText
    private lateinit var etPassword: EditText
    private lateinit var btnIngresar: Button
    private lateinit var tvCrearCuenta: TextView

    private var contenedorPrincipal: View? = null

    private lateinit var dbHelper: DataBaseHelper

    // Objetos para el funcionamiento de Google, Facebook y Firebase
    private lateinit var auth: FirebaseAuth
    private lateinit var credentialManager: CredentialManager
    private lateinit var callbackManager: CallbackManager
    private lateinit var btnGoogle: ImageButton
    private lateinit var btnFacebook: ImageButton

    // Objetos para manejar el sensor de luz ambiental
    private var sensorManager: SensorManager? = null
    private var sensorLuz: Sensor? = null

    // Evita lanzar HomeActivity más de una vez en el mismo ciclo
    private var navegandoAHome = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        // Enlazar el contenedor raíz y el texto para crear una cuenta
        contenedorPrincipal = findViewById(R.id.main)
        tvCrearCuenta = findViewById(R.id.tvCrearCuenta)

        // Enlazar los campos de texto y botones
        etCorreo = findViewById(R.id.etCorreo)
        etPassword = findViewById(R.id.etPass)
        btnIngresar = findViewById(R.id.btnIngresar)
        btnGoogle = findViewById(R.id.btnGoogle)
        // Si en tu XML ya cambiaste el ID a btnFacebook, usa R.id.btnFacebook
        btnFacebook = findViewById(R.id.btnTwitter)

        // Inicializar la conexión con la base de datos local
        dbHelper = DataBaseHelper(this)

        // Inicializar Firebase Auth, Credential Manager y Facebook CallbackManager
        auth = FirebaseAuth.getInstance()
        credentialManager = CredentialManager.create(this)
        callbackManager = CallbackManager.Factory.create()

        configurarFacebookLogin()

        // Inicializar el administrador de sensores y obtener el sensor de luz
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        sensorLuz = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)

        // Validar si el dispositivo cuenta con sensor de luz
        if (sensorLuz == null) {
            Toast.makeText(this, "Este dispositivo no tiene sensor de luz", Toast.LENGTH_SHORT).show()
        }

        // Evento para iniciar sesión con correo y contraseña
        btnIngresar.setOnClickListener {
            iniciarSesion()
        }

        // Evento para iniciar sesión con Google
        btnGoogle.setOnClickListener {
            iniciarSesionGoogle()
        }

        // Evento para iniciar sesión con Facebook
        btnFacebook.setOnClickListener {
            iniciarSesionFacebook()
        }

        // Evento para ir a la pantalla de registro
        tvCrearCuenta.setOnClickListener {
            val intent = Intent(this, RegistroActivity::class.java)
            startActivity(intent)
        }
    }

    private fun guardarSesionLocal(activa: Boolean) {
        val prefs = getSharedPreferences("sesion_app", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("sesion_local_activa", activa).apply()
    }

    private fun tieneSesionLocalActiva(): Boolean {
        val prefs = getSharedPreferences("sesion_app", Context.MODE_PRIVATE)
        return prefs.getBoolean("sesion_local_activa", false)
    }

    private fun irAHome() {
        if (navegandoAHome || isFinishing || isDestroyed) return
        navegandoAHome = true
        val intent = Intent(this, HomeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
        finish()
    }

    // Método para validar e iniciar sesión con la base de datos local
    private fun iniciarSesion() {
        val correo = etCorreo.text.toString().trim()
        val pass = etPassword.text.toString().trim()

        if (correo.isEmpty() || pass.isEmpty()) {
            Toast.makeText(this, "Complete todos los campos", Toast.LENGTH_SHORT).show()
            return
        }

        // Consultar credenciales en la BD local
        val resultado = dbHelper.inisiarSesion(correo, pass)

        if (resultado) {
            guardarSesionLocal(true)
            Toast.makeText(this, "Bienvenido", Toast.LENGTH_SHORT).show()
            irAHome()
        } else {
            Toast.makeText(this, "Credenciales incorrectas", Toast.LENGTH_SHORT).show()
        }
    }

    // Método para autenticar en Firebase con Google
    private fun autenticaFirebase(idToken: String) {
        val credencialFirebase = GoogleAuthProvider.getCredential(idToken, null)

        auth.signInWithCredential(credencialFirebase).addOnCompleteListener(this) { inicio ->
            if (inicio.isSuccessful) {
                val usuario = auth.currentUser
                Toast.makeText(this, "Bienvenido ${usuario?.displayName}", Toast.LENGTH_SHORT).show()
                irAHome()
            } else {
                Toast.makeText(
                    this,
                    "Error al iniciar con Firebase: ${inicio.exception?.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    // Método para procesar la credencial obtenida de Google
    private fun procesarCredencial(credential: Credential) {
        if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            try {
                val credencialGoogle = GoogleIdTokenCredential.createFrom(credential.data)
                autenticaFirebase(credencialGoogle.idToken)
            } catch (e: GoogleIdTokenParsingException) {
                Toast.makeText(this, "Credencial Inválida", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(this, "Credencial no compatible con Google Sign-In", Toast.LENGTH_SHORT).show()
        }
    }

    // Método para iniciar sesión usando Google Identity / Credential Manager
    private fun iniciarSesionGoogle() {
        val inicioGoogle = GetSignInWithGoogleOption.Builder(
            getString(R.string.default_web_client_id)
        ).build()

        val solicitud = GetCredentialRequest.Builder()
            .addCredentialOption(inicioGoogle)
            .build()

        lifecycleScope.launch {
            try {
                val resultado = credentialManager.getCredential(
                    context = this@MainActivity,
                    request = solicitud
                )
                procesarCredencial(resultado.credential)
            } catch (e: GetCredentialException) {
                Toast.makeText(
                    this@MainActivity,
                    "Error al iniciar: ${e.localizedMessage ?: e.javaClass.simpleName}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    // Registrar callback de Facebook SDK y autenticar en Firebase con el accessToken
    private fun configurarFacebookLogin() {
        LoginManager.getInstance().registerCallback(
            callbackManager,
            object : FacebookCallback<LoginResult> {
                override fun onSuccess(result: LoginResult) {
                    autenticarFirebaseConFacebook(result.accessToken.token)
                }

                override fun onCancel() {
                    Toast.makeText(
                        this@MainActivity,
                        "Inicio con Facebook cancelado",
                        Toast.LENGTH_SHORT
                    ).show()
                }

                override fun onError(error: FacebookException) {
                    Toast.makeText(
                        this@MainActivity,
                        "Error con Facebook: ${error.localizedMessage ?: error.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        )
    }

    // Método para iniciar sesión con Facebook
    private fun iniciarSesionFacebook() {
        LoginManager.getInstance().logInWithReadPermissions(
            activity = this,
            permissions = listOf("public_profile")
        )
    }

    // Intercambia el token de acceso de Facebook por una credencial de Firebase Auth
    private fun autenticarFirebaseConFacebook(accessToken: String) {
        val credential = FacebookAuthProvider.getCredential(accessToken)
        auth.signInWithCredential(credential).addOnCompleteListener(this) { task ->
            if (task.isSuccessful) {
                val usuario = auth.currentUser
                Toast.makeText(
                    this,
                    "Bienvenido ${usuario?.displayName ?: usuario?.email ?: "usuario"}",
                    Toast.LENGTH_SHORT
                ).show()
                irAHome()
            } else {
                Toast.makeText(
                    this,
                    "Error al iniciar con Facebook en Firebase: ${task.exception?.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        callbackManager.onActivityResult(requestCode, resultCode, data)
        super.onActivityResult(requestCode, resultCode, data)
    }

    // Mantiene la sesión activa si ya había un usuario autenticado o sesión local activa
    override fun onStart() {
        super.onStart()
        navegandoAHome = false
        if (auth.currentUser != null || tieneSesionLocalActiva()) {
            irAHome()
        }
    }

    // Se ejecuta cuando cambia el valor leído por el sensor de luz
    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type == Sensor.TYPE_LIGHT && event.values.isNotEmpty()) {
            val luz = event.values[0]

            // Solo cambia lo de atrás (fuera del cuadro): negro en oscuridad baja, blanco con luz
            if (luz < 20f) {
                contenedorPrincipal?.setBackgroundColor(Color.BLACK)
            } else {
                contenedorPrincipal?.setBackgroundColor(Color.WHITE)
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // Sin cambios necesarios
    }

    // Registrar el sensor cuando la actividad vuelve a estar visible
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

    // Liberar el sensor cuando la actividad pasa a segundo plano
    override fun onPause() {
        super.onPause()
        sensorManager?.unregisterListener(this)
    }
}