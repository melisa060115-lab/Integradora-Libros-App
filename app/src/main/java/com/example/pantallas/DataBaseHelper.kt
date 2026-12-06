package com.examplee.pantallas

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.examplee.pantallas.model.LibroFavorito

// CREAR CLASE DATABASEHELPER QUE HEREDA DE SQLITEOPENHELPER
class DataBaseHelper(context: Context) : SQLiteOpenHelper(
    context,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
) {

    // DATOS DE LA BASE DE DATOS
    companion object {

        // INFORMACION DE LA BD
        private const val DATABASE_NAME = "libros.db"
        private const val DATABASE_VERSION = 3

        // INFORMACION DE LA TABLA USUARIOS
        private const val TABLE_USUARIOS = "usuarios"
        private const val COL_ID = "id"
        private const val COL_NOMBRE = "nombre"
        private const val COL_CORREO = "correo"
        private const val COL_PASSWORD = "password"
        private const val COL_TELEFONO = "telefono"

        // INFORMACION DE LA TABLA FAVORITOS
        private const val TABLE_FAVORITOS = "favoritos_libros"
        private const val COL_ID_FAVORITO = "id"
        private const val COL_LIBRO_ID = "libro_id"
        private const val COL_TITULO = "titulo"
        private const val COL_AUTOR = "autor"
        private const val COL_ANIO = "anio"
        private const val COL_IMAGEN = "imagen"

        // CREAR TABLA DE USUARIOS
        private const val CREATE_TABLE_USUARIOS = """
            CREATE TABLE $TABLE_USUARIOS(
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_NOMBRE TEXT NOT NULL,
                $COL_CORREO TEXT NOT NULL,
                $COL_PASSWORD TEXT NOT NULL,
                $COL_TELEFONO TEXT NOT NULL
            )
        """

        // CREAR TABLA DE FAVORITOS
        private const val CREATE_TABLE_FAVORITOS = """
            CREATE TABLE $TABLE_FAVORITOS(
                $COL_ID_FAVORITO INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_LIBRO_ID TEXT UNIQUE NOT NULL,
                $COL_TITULO TEXT NOT NULL,
                $COL_AUTOR TEXT,
                $COL_ANIO INTEGER,
                $COL_IMAGEN TEXT
            )
        """
    }

    // METODO ONCREATE PARA CREAR LAS TABLAS
    override fun onCreate(db: SQLiteDatabase) {
        // Crear tabla de usuarios
        db.execSQL(CREATE_TABLE_USUARIOS)
        // Crear tabla de favoritos
        db.execSQL(CREATE_TABLE_FAVORITOS)
    }

    // VERIFICAR SI UNA TABLA EXISTE EN SQLITE
    private fun existeTabla(db: SQLiteDatabase, nombreTabla: String): Boolean {
        // Consultar el catálogo interno de SQLite por el nombre de tabla
        val cursor = db.rawQuery(
            "SELECT name FROM sqlite_master WHERE type='table' AND name=?",
            arrayOf(nombreTabla)
        )
        // Verificar si existe al menos una fila
        val tablaEncontrada = cursor.count > 0
        // Cerrar el cursor
        cursor.close()
        return tablaEncontrada
    }

    // METODO ONUPGRADE PARA ACTUALIZAR LA BASE DE DATOS
    override fun onUpgrade(
        db: SQLiteDatabase,
        oldVersion: Int,
        newVersion: Int
    ) {
        // Verificar que la tabla de usuarios exista
        if (!existeTabla(db, TABLE_USUARIOS)) {
            db.execSQL(CREATE_TABLE_USUARIOS)
        }

        // Actualizar estructura si la versión anterior era menor a 3
        if (oldVersion < 3) {
            // Revisar si existe la tabla de favoritos antes de renombrarla
            if (existeTabla(db, TABLE_FAVORITOS)) {
                // Renombrar la tabla anterior
                db.execSQL(
                    "ALTER TABLE $TABLE_FAVORITOS RENAME TO favoritos_libros_antigua"
                )

                // Crear la nueva tabla de favoritos
                db.execSQL(CREATE_TABLE_FAVORITOS)

                // Copiar los registros anteriores compatibles
                db.execSQL("""
                    INSERT OR IGNORE INTO $TABLE_FAVORITOS
                    ($COL_LIBRO_ID, $COL_TITULO, $COL_AUTOR, $COL_ANIO, $COL_IMAGEN)
                    SELECT
                    CAST(libro_id AS TEXT),
                    titulo,
                    autor,
                    NULL,
                    imagen
                    FROM favoritos_libros_antigua
                """)

                // Eliminar la tabla antigua
                db.execSQL("DROP TABLE IF EXISTS favoritos_libros_antigua")
            } else {
                // Crear directamente la tabla de favoritos si no existía
                db.execSQL(CREATE_TABLE_FAVORITOS)
            }
        }
    }

    // METODO PARA REGISTRAR UN USUARIO
    fun registrarUsuario(
        nombre: String,
        correo: String,
        password: String,
        telefono: String
    ): Boolean {
        val db = writableDatabase

        val datos = ContentValues().apply {
            put(COL_NOMBRE, nombre)
            put(COL_CORREO, correo)
            put(COL_PASSWORD, password)
            put(COL_TELEFONO, telefono)
        }

        val resultado = db.insert(TABLE_USUARIOS, null, datos)

        db.close()

        return resultado != -1L
    }

    // METODO PARA INICIAR SESION
    fun inisiarSesion(corre: String, password: String): Boolean {
        val db = readableDatabase

        val query_sql = """
            SELECT * FROM $TABLE_USUARIOS
            WHERE $COL_CORREO = ? AND $COL_PASSWORD = ?
        """.trimIndent()

        val cursor = db.rawQuery(
            query_sql,
            arrayOf(corre, password)
        )

        val usuarioEncontrado = cursor.count > 0

        cursor.close()
        db.close()

        return usuarioEncontrado
    }

    // METODO PARA GUARDAR UN LIBRO EN FAVORITOS
    fun guardarLibroFavorito(
        libroId: String,
        titulo: String,
        autor: String,
        anio: Int,
        imagen: String
    ): Boolean {
        val db = writableDatabase

        val valores = ContentValues().apply {
            put(COL_LIBRO_ID, libroId)
            put(COL_TITULO, titulo)
            put(COL_AUTOR, autor)
            put(COL_ANIO, anio)
            put(COL_IMAGEN, imagen)
        }

        val resultado = db.insertWithOnConflict(
            TABLE_FAVORITOS,
            null,
            valores,
            SQLiteDatabase.CONFLICT_IGNORE
        )

        db.close()

        return resultado != -1L
    }

    // METODO PARA ELIMINAR UN LIBRO DE FAVORITOS
    fun eliminarLibroFavorito(libroId: String): Boolean {
        val db = writableDatabase

        val filas_afectadas = db.delete(
            TABLE_FAVORITOS,
            "$COL_LIBRO_ID = ?",
            arrayOf(libroId)
        )

        db.close()

        return filas_afectadas > 0
    }

    // METODO PARA VERIFICAR SI UN LIBRO ESTA REGISTRADO
    fun existeLibroFavorito(libroId: String): Boolean {
        val db = readableDatabase

        val cursor = db.rawQuery(
            "SELECT $COL_LIBRO_ID FROM $TABLE_FAVORITOS WHERE $COL_LIBRO_ID = ?",
            arrayOf(libroId)
        )

        val existe = cursor.moveToFirst()

        cursor.close()
        db.close()

        return existe
    }

    // METODO PARA CONSULTAR TODOS LOS LIBROS FAVORITOS
    fun obtenerLibrosFavoritos(): List<LibroFavorito> {
        val listaFavoritos = mutableListOf<LibroFavorito>()

        val db = readableDatabase

        val cursor = db.rawQuery(
            "SELECT * FROM $TABLE_FAVORITOS",
            null
        )

        try {
            if (cursor.moveToFirst()) {
                do {
                    val libro = LibroFavorito(
                        libroId = cursor.getString(
                            cursor.getColumnIndexOrThrow(COL_LIBRO_ID)
                        ),
                        titulo = cursor.getString(
                            cursor.getColumnIndexOrThrow(COL_TITULO)
                        ),
                        autor = cursor.getString(
                            cursor.getColumnIndexOrThrow(COL_AUTOR)
                        ) ?: "",
                        anio = cursor.getInt(
                            cursor.getColumnIndexOrThrow(COL_ANIO)
                        ),
                        imagen = cursor.getString(
                            cursor.getColumnIndexOrThrow(COL_IMAGEN)
                        ) ?: ""
                    )

                    listaFavoritos.add(libro)
                } while (cursor.moveToNext())
            }
        } finally {
            cursor.close()
            db.close()
        }

        return listaFavoritos
    }
}