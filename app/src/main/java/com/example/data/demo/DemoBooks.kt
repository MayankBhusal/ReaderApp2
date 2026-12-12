package com.example.data.demo

import com.example.data.parser.TextChapterizer
import com.example.model.ImportedDocument

object DemoBooks {

    private const val SPANISH_STORY_RAW = """
En el corazón del barrio de Santa Cruz, donde las calles se estrechan como ríos de piedra blanca y sombra fresca, vivía Mateo, un viejo relojero de manos pacientes y mirada curiosa. Su pequeño taller cabía apenas entre una panadería que olía a canela cada mañana y una librería polvorienta cuyos escaparates guardaban mapas antiguos de Andalucía. Sobre la puerta de madera verde colgaba un cartel pintado a mano que decía simplemente: "Tiempo reparado con calma".

Cada amanecer, antes de que el sol calentara las macetas de geranios en los balcones, Mateo abría los postigos y encendía su lámpara de latón. Sobre el banco de roble reposaban docenas de mecanismos diminutos: ruedas dentadas de bronce, muelles tan finos como un cabello y esferas de porcelana con números romanos que habían medido siglos enteros. Para él, cada reloj averiado no era un objeto roto, sino una historia que había perdido el aliento y necesitaba escuchar de nuevo su propio pulso.

Una tarde de octubre, mientras la lluvia golpeaba suavemente los cristales del escaparate, una joven llamada Clara entró empapada en el taller. Llevaba en las manos una caja de terciopelo azul desgastado por los años. Sin decir palabra al principio, colocó la caja sobre el mostrador y la abrió con cuidado. Dentro descansaba un reloj de bolsillo de plata, grabado con pequeñas golondrinas alrededor del borde, cuyas agujas permanecían inmóviles desde hacía décadas.

—Era de mi abuelo —explicó Clara con voz serena—. Viajó en barco desde Cádiz hasta Buenos Aires con este reloj en el chaleco. Cuando regresó a Sevilla muchos años después, dijo que el reloj se había detenido exactamente en el instante en que volvió a ver la torre de la Giralda desde el tren. Nadie en la familia ha querido abrirlo por miedo a estropear la memoria que guarda.

Mateo tomó su lupa de aumento, la ajustó sobre el ojo derecho e inclinó la cabeza bajo la luz dorada de la lámpara. Con unas pinzas finas levantó la tapa trasera de plata. Al instante descubrió que no faltaba ninguna pieza, pero una minúscula mota de arena dorada se había alojado entre el volante y el rubí principal, deteniendo el movimiento como un pequeño ancla invisible. Sonrió con ternura al comprender aquel misterio silencioso.

—No está roto, Clara —murmuró el relojero mientras limpiaba con un pincel de marta el engranaje—. A veces un grano de arena de otro continente basta para detener el tiempo entero. Si tienes paciencia hasta mañana al mediodía, volverás a escuchar el mismo latido que acompañó a tu abuelo al cruzar el océano.

Durante toda la noche, mientras la ciudad dormía bajo un cielo despejado tras la tormenta, Mateo desmontó cada tornillo, aceitó los ejes con una gota casi invisible de lubricante y pulió el cristal hasta devolverle su transparencia original. Cuando las campanas de la catedral anunciaron las seis de la mañana, dio cuerda suavemente a la corona. Un tic-tac limpio, constante y cálido llenó el silencio del taller como un corazón recién despertado.

Al regresar Clara al día siguiente, el sol iluminaba el polvo suspendido en el aire de la tienda. Mateo le entregó la caja abierta. Ella acercó el reloj a su oído, cerró los ojos y dejó escapar una sonrisa luminosa al escuchar aquel compás antiguo. No era solo un instrumento para contar horas: era un puente vivo entre dos orillas del mundo y dos generaciones que volvían a encontrarse en el mismo segundo.
"""

    fun createSpanishDemoStory(): ImportedDocument {
        val cleaned = TextChapterizer.cleanImportedText(SPANISH_STORY_RAW)
        val chapters = TextChapterizer.splitIntoMicroChapters(
            cleanedText = cleaned,
            baseTitle = "El Relojero de Sevilla",
            targetWords = 300,
            minWords = 240,
            maxWords = 400
        )
        return ImportedDocument(
            title = "El Relojero de Sevilla",
            author = "Cuento de Lectura",
            languageCode = "es",
            sourceType = "DEMO",
            chapters = chapters,
            totalWords = chapters.sumOf { it.wordCount }
        )
    }
}
