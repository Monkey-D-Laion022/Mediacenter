package com.centromedia.data

/**
 * Catálogo de servicios oficiales, gratuitos y legales.
 * La disponibilidad cambia según el país y el momento: siempre confirmá en el sitio oficial.
 */
object Catalog {
    val platforms = listOf(
        Platform("Cine.ar Play", "Cine, series, documentales y cortos argentinos (INCAA)", "Registro gratuito", "Catálogo centrado en producción argentina", "https://play.cine.ar", "AR"),
        Platform("Cont.ar", "Contenidos públicos: series, documentales, material de archivo", "Registro gratuito", "Contenido de producción nacional", "https://www.cont.ar", "AR"),
        Platform("Pluto TV", "Canales en vivo y catálogo a demanda de películas, series y documentales", "No requiere cuenta", "Con anuncios; el catálogo cambia por país", "https://pluto.tv", "AR,ES,MX,CL,CO,US,GLOBAL"),
        Platform("Plex (gratis)", "Películas, series y canales en vivo con anuncios", "Cuenta gratuita recomendada", "Con anuncios; el catálogo varía por país", "https://watch.plex.tv", "AR,ES,MX,CL,CO,US,GLOBAL"),
        Platform("Mercado Play", "Series y películas gratis dentro de Mercado Libre", "Cuenta de Mercado Libre", "Con anuncios; disponible según país", "https://www.mercadolibre.com.ar/mercado-play", "AR,MX,BR,CL,CO"),
        Platform("ViX", "Películas, series y canales con anuncios (plan gratuito)", "Registro gratuito", "Con anuncios; algunos contenidos son premium", "https://vix.com", "AR,MX,CL,CO,ES,US"),
        Platform("Canela TV", "Películas, series y novelas en español con anuncios", "Puede requerir registro", "Con anuncios; disponibilidad por país", "https://www.canela.tv", "AR,MX,CL,CO,US"),
        Platform("DistroTV", "Canales en vivo y cine independiente, documentales", "No requiere cuenta", "Con anuncios", "https://www.distro.tv", "GLOBAL"),
        Platform("RTVE Play", "Cine español, series, documentales y archivo de la TV pública", "Registro gratuito", "Parte del catálogo solo se ve desde España", "https://www.rtve.es/play/", "ES,GLOBAL"),
        Platform("Tubi", "Gran catálogo de películas y series con anuncios", "No requiere cuenta", "Oficialmente en EE. UU. y otros países; no lo uses con VPN si incumple sus términos", "https://tubitv.com", "US,MX,ES,GLOBAL"),
        Platform("Rakuten TV (gratis)", "Sección gratuita con anuncios", "Registro gratuito", "Disponible en Europa", "https://rakuten.tv", "ES,GLOBAL"),
        Platform("YouTube (canales oficiales)", "Películas y documentales subidos por sus titulares (p. ej. Blender, estudios, TV públicas)", "No requiere cuenta", "Verificá que el canal sea el oficial", "https://www.youtube.com", "GLOBAL"),
        Platform("Internet Archive", "Cine de dominio público, documentales, audio libre", "No requiere cuenta", "Solo material con derechos libres o donado", "https://archive.org/details/movies", "GLOBAL", official = false),
        Platform("Vimeo (cine independiente)", "Cortos y películas de autores que las comparten gratis", "No requiere cuenta", "Depende de cada autor", "https://vimeo.com/watch", "GLOBAL", official = false)
    )

    val regions = listOf("AR" to "Argentina", "ES" to "España", "MX" to "México", "CL" to "Chile", "CO" to "Colombia", "US" to "EE. UU.", "GLOBAL" to "Todos")

    fun platformsFor(region: String): List<Platform> =
        if (region == "GLOBAL") platforms
        else platforms.filter { p -> p.regions.split(",").let { region in it || "GLOBAL" in it } }

    val education = listOf(
        EduSource("Khan Academy", "Educación", "Español / Inglés", "Cursos", "https://es.khanacademy.org", "Matemáticas, ciencias, economía y más. Gratis."),
        EduSource("MIT OpenCourseWare", "Educación", "Inglés", "Cursos", "https://ocw.mit.edu", "Cursos universitarios del MIT con clases en video."),
        EduSource("TED Talks", "Conferencias", "Español / Inglés", "Corto (< 30 min)", "https://www.ted.com/talks", "Charlas de 5–20 minutos con subtítulos."),
        EduSource("Coursera / edX (modo oyente)", "Cursos", "Español / Inglés", "Cursos", "https://www.edx.org", "Muchos cursos se pueden auditar sin costo."),
        EduSource("Crash Course (YouTube)", "Educación", "Inglés", "Corto (< 30 min)", "https://www.youtube.com/@crashcourse", "Historia, ciencia y literatura en videos cortos."),
        EduSource("Blender Studio · Películas abiertas", "Cine libre", "Inglés", "Corto (< 30 min)", "https://studio.blender.org/films/", "Cortos animados con licencia Creative Commons."),
        EduSource("Wikimedia Commons · Videos", "Cultura libre", "Varios", "Varios", "https://commons.wikimedia.org/wiki/Category:Videos", "Videos con licencias libres."),
        EduSource("Open Culture", "Cultura", "Inglés", "Varios", "https://www.openculture.com/freemoviesonline", "Selección de películas, cursos y documentales gratuitos."),
        EduSource("Cine.ar Play · Documentales", "Documentales", "Español", "Medio (30–90 min)", "https://play.cine.ar", "Documentales argentinos del INCAA."),
        EduSource("RTVE Play · Documentales", "Documentales", "Español", "Medio (30–90 min)", "https://www.rtve.es/play/documentales/", "Documentales de la TV pública española."),
        EduSource("Canal Encuentro", "Educación", "Español", "Corto (< 30 min)", "https://www.educ.ar", "Contenido educativo público argentino."),
        EduSource("Internet Archive · Prelinger", "Historia", "Inglés", "Corto (< 30 min)", "https://archive.org/details/prelinger", "Archivo histórico de películas educativas e industriales.")
    )
}
