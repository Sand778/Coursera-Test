package com.rutamall.nucleo.datos

import com.rutamall.nucleo.R
import com.rutamall.nucleo.textos.txt

/** El nombre que se muestra; `titulo` es el dato con el que se busca. */
val Categoria.nombre: String
    get() =
        when (this) {
            Categoria.COMIDA -> txt(R.string.comun_restaurantes)
            Categoria.CAFE -> txt(R.string.comun_cafe_y_postres)
            Categoria.MODA -> txt(R.string.comun_ropa)
            Categoria.CALZADO -> txt(R.string.comun_zapatos)
            Categoria.DEPORTES -> txt(R.string.comun_deportes)
            Categoria.TECNOLOGIA -> txt(R.string.comun_tecnologia)
            Categoria.BELLEZA -> txt(R.string.comun_belleza)
            Categoria.JOYERIA -> txt(R.string.comun_joyeria)
            Categoria.ACCESORIOS -> txt(R.string.comun_accesorios_y_opticas)
            Categoria.DEPARTAMENTOS -> txt(R.string.comun_tiendas_por_departamento)
            Categoria.HOGAR -> txt(R.string.comun_hogar_y_ferreteria)
            Categoria.SUPERMERCADO -> txt(R.string.comun_supermercado)
            Categoria.NINOS -> txt(R.string.comun_ninos_y_juguetes)
            Categoria.ENTRETENIMIENTO -> txt(R.string.comun_diversion_y_cine)
            Categoria.SALUD -> txt(R.string.comun_salud)
            Categoria.BANCOS -> txt(R.string.comun_bancos_y_dinero)
            Categoria.SERVICIOS -> txt(R.string.comun_servicios)
            Categoria.REGALOS -> txt(R.string.comun_regalos_y_libros)
            Categoria.AUTOMOTRIZ -> txt(R.string.comun_autos)
            Categoria.MASCOTAS -> txt(R.string.comun_mascotas)
        }
