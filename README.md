# Centro Media (Android)

Convierte tu Android en un centro multimedia personal, gratuito y legal. Kotlin + Jetpack Compose + Media3.

## Qué incluye
1. **Centro multimedia**: inicio con acceso a todo (biblioteca, música, plataformas, documentales, servidor web, organizador).
2. **Biblioteca de películas y series**: videos locales agrupados por serie/temporada/película con carátula, buscador y reproducción; cliente **Jellyfin** (bibliotecas, carpetas, búsqueda, género, carátulas y sinopsis del servidor, streaming por la red).
3. **Música**: canciones, artistas, álbumes, listas de reproducción, favoritos, aleatorio, historial, buscador, reproducción en segundo plano con notificación.
4. **Plataformas gratuitas y legales**: catálogo por país (Cine.ar Play, Pluto TV, Plex, Mercado Play, ViX, RTVE Play, etc.) con contenido, registro, limitaciones y enlace oficial.
5. **Reproductor universal**: video con subtítulos externos (.srt/.vtt/.ass), volumen, velocidad, pantalla completa/girar, lista, continuidad, PiP; más un **reproductor web** servido por el celular para abrir desde el portátil (con PIN).
6. **Documentales y educación**: búsqueda en Internet Archive (dominio público/licencias libres) por categoría, idioma y duración, fuentes educativas con enlaces originales y favoritos.
7. **Organizador automático**: clasifica, renombra, detecta duplicados y descarga carátulas/sinopsis (TMDB con tu propia clave). **Copia, nunca borra.** Actualización automática cada 12 h.

## Subir a GitHub y compilar
1. Creá un repositorio vacío en GitHub.
2. Creá a mano `.github/workflows/unzip.yml` y `.github/workflows/build.yml` con el contenido de la carpeta `workflows/` de este zip (GitHub no permite que un workflow cree workflows).
3. Subí `CentroMedia.zip` a la raíz del repo: **unzip.yml** lo descomprime y hace commit.
4. El commit dispara **build.yml**: pestaña *Actions* → ejecución → *Artifacts* → `CentroMedia-debug-apk`.
5. Instalá el APK (permití «instalar apps desconocidas»).

## Notas
- Usá solo contenido propio o que tengas derecho a reproducir. La disponibilidad de las plataformas varía según país.
- Claves (TMDB) y datos de Jellyfin se cargan dentro de la app; no están en el código.
- minSdk 24, targetSdk 34. Sin DRM.
