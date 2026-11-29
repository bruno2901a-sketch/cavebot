package com.rotabot

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import com.rotabot.core.CoreConfig
import com.rotabot.core.Decision
import com.rotabot.core.Navigator
import com.rotabot.core.PinModel

private const val RECLIQUE_SEM_MOVER_MS = 500L
private const val AVISO_ALARME_SEM_CHEGADA_MS = 180000L

object Rota {
    @Volatile var limiteAlarmeMs: Long = 30000L
    @Volatile var cancelarAutoloot = false
    @Volatile var intervaloCliqueMs: Long = 700L
    @Volatile var lutas: Int = 0
    @Volatile var autoloots: Int = 0
    @Volatile var chegadasConfirmadas: Int = 0
    @Volatile var pulosPino: Int = 0
    @Volatile var pixelsPorCasa: Float = Cal.PIXELS_POR_CASA_PADRAO
    @Volatile var tamanhoCasaPx: Float = Cal.TAMANHO_CASA_PX_PADRAO
    @Volatile var limiarMinimapaParado: Float = Cal.LIMIAR_MINIMAPA_PARADO_PADRAO
    @Volatile var refBarraTituloX: Float = Cal.REF_BARRA_TITULO_X_PADRAO
    @Volatile var refBarraTituloY: Float = Cal.REF_BARRA_TITULO_Y_PADRAO
    @Volatile var capturadorQuadroLoot: (() -> Bitmap?)? = null
    @Volatile var intervaloLootMs: Long = 100L
    @Volatile var maxAutolootMs: Long = 40000L

    private val pendentes = java.util.concurrent.ConcurrentLinkedQueue<() -> Unit>()
    private fun aplicarPendentes() { while (true) (pendentes.poll() ?: return).invoke() }

    private var coreConfig = CoreConfig()
    @Volatile private var navigator: Navigator? = null
    private var ultimoUriSom = ""
    private var ultimoVolume = 80
    private var inicioBuscaPinoAtualEm = 0L
    private var alarmeSemChegadaTocando = false
    private var versaoRegistradaNoLog = false
    private var tentativaClique = 0

    fun carregar(ctx: Context, inicio: Int, fim: Int, larguraTela: Int) {
        val catalogo = CatalogoPinos.validar(ctx, inicio, fim)
        check(catalogo.valido) { catalogo.erro ?: "Catálogo de pinos vazio." }
        val cfg = coreConfig
        val pinModels = ArrayList<PinModel>(catalogo.ids.size)
        for (n in catalogo.ids) {
            val raw = ctx.assets.open("pins/p%02d.png".format(n)).use {
                BitmapFactory.decodeStream(it)
            } ?: error("Não foi possível decodificar o pino $n.")
            val bmp = if (raw.width == 26 && raw.height == 26) raw
            else Bitmap.createScaledBitmap(raw, 26, 26, true).also { if (it !== raw) raw.recycle() }
            val pixels = IntArray(26 * 26)
            bmp.getPixels(pixels, 0, 26, 0, 0, 26, 26)
            pinModels.add(PinModel(n, pixels, 26, 26, cfg))
            bmp.recycle()
        }
        val novoNavigator = Navigator(cfg, pinModels, 0, null)
        pendentes.add {
            navigator = novoNavigator
            resetarInterno()
        }
        BotService.pararAlarme()
    }

    /** Atualiza o mesmo objeto de configuração usado pelo Navigator ativo. */
    fun atualizarCoreConfig(valores: Map<String, Double>) {
        pendentes.add { coreConfig.fromMap(valores) }
    }

    fun resetar() {
        BotService.pararAlarme()
        lutas = 0; autoloots = 0; chegadasConfirmadas = 0; pulosPino = 0
        pendentes.add { resetarInterno() }
    }

    private fun resetarInterno() {
        inicioBuscaPinoAtualEm = 0L
        alarmeSemChegadaTocando = false
        versaoRegistradaNoLog = false
        tentativaClique = 0
        cancelarAutoloot = false
        lutas = 0; autoloots = 0; chegadasConfirmadas = 0; pulosPino = 0
        navigator?.reset()
        BatalhaEngine.resetar()
        BotService.pararAlarme()
    }

    fun retomarPausaPinoPerdido() {
        pendentes.add { inicioBuscaPinoAtualEm = 0L; alarmeSemChegadaTocando = false }
    }

    fun passoSoAlarme(tela: Bitmap, context: Context, uriSom: String, volume: Int): String {
        aplicarPendentes()
        ultimoUriSom = uriSom; ultimoVolume = volume
        if (tela.height > tela.width) return "Aguardando o jogo em paisagem"
        val agora = SystemClock.uptimeMillis()
        val limiteSeg = (limiteAlarmeMs / 1000L).coerceAtLeast(1L)
        val st = BatalhaEngine.atualizar(tela, agora, context, limiteAlarmeMs)
        if (st.alarmeDevido) {
            BotService.tocarAlarme(context, uriSom, volume)
            return "ALARME: batalha há ${(agora - st.inicioLutaMs) / 1000L}s"
        }
        if (!st.lutaConfirmada) BotService.pararAlarme()
        return when {
            st.lutaConfirmada -> "Batalha: ${(agora - st.inicioLutaMs) / 1000L}s de ${limiteSeg}s"
            st.fase == BatalhaEngine.Fase.CONFIRMANDO_INICIO -> "Verificando..."
            else -> "Sem monstros na Batalha"
        }
    }

    fun passo(
        tela: Bitmap, context: Context, usaLoot: Boolean, usaAlerta: Boolean,
        uriSom: String, volume: Int, tocar: (Float, Float) -> Unit
    ): String {
        aplicarPendentes()
        ultimoUriSom = uriSom; ultimoVolume = volume
        if (!versaoRegistradaNoLog) {
            versaoRegistradaNoLog = true
            LogRota.registrarPasso(context, "VERSAO Rota ${BuildConfig.VERSION_NAME} | NAVEGADOR=CORE | tela=${tela.width}x${tela.height}", tela)
        }
        if (tela.height > tela.width) {
            val texto = "CELULAR EM RETRATO (pausado)"
            LogRota.registrarPasso(context, texto, tela)
            return texto
        }
        val agora = SystemClock.uptimeMillis()
        val estadoBatalha = BatalhaEngine.atualizar(tela, agora, context, if (usaAlerta) limiteAlarmeMs else null)
        if (estadoBatalha.iniciouAgora) lutas++
        if (estadoBatalha.lutaConfirmada) {
            if (estadoBatalha.alarmeDevido) BotService.tocarAlarme(context, uriSom, volume)
            else BotService.pararAlarme()
            val texto = "LUTA ${(agora - estadoBatalha.inicioLutaMs) / 1000L}s - navegação aguardando"
            LogRota.registrarPasso(context, texto, tela)
            return texto
        }
        BotService.pararAlarme()
        val texto = passoInterno(tela, context, tocar)
        LogRota.registrarPasso(context, texto, tela)
        return texto
    }

    private fun passoInterno(tela: Bitmap, context: Context, tocar: (Float, Float) -> Unit): String {
        if (tela.height > tela.width) return "CELULAR EM RETRATO (pausado)"
        val nav = navigator ?: return "SEM ÍCONES CARREGADOS"
        val w0 = tela.width
        val h0 = tela.height
        val h = tela.height
        val x0 = (w0 * 0.848).toInt()
        val y0 = (h0 * 0.135).toInt()
        val x1 = (w0 * 0.996).toInt()
        val y1 = (h * 0.615).toInt()
        val rw = x1 - x0
        val rh = y1 - y0
        if (rw <= 0 || rh <= 0) return "SEM CRUZ"
        val mini = IntArray(rw * rh)
        tela.getPixels(mini, 0, rw, x0, y0, rw, rh)
        val d = nav.step(mini, rw, rh, x0, y0, tela.width, SystemClock.uptimeMillis())
        return when (d.tipo) {
            Decision.Tipo.CLICK -> {
                val toque = clicarComDeslocamento(tela, x0, y0, x1, y1, d.x, d.y, d.alvoId, context, tocar)
                "CLICK pino=#${d.alvoId} motivo=${d.motivo} pos=(${toque.first.toInt()},${toque.second.toInt()}) ${d.debug}"
            }
            Decision.Tipo.ADVANCE -> {
                chegadasConfirmadas = nav.chegadas
                LogRota.registrarPasso(context, "ADVANCE pino=#${d.alvoId} motivo=${d.motivo} ${d.debug}", tela)
                "ADVANCE pino=#${d.alvoId} motivo=${d.motivo}"
            }
            Decision.Tipo.WAIT, Decision.Tipo.SEARCH -> {
                LogRota.registrarPasso(context, d.toString(), tela)
                d.toString()
            }
            Decision.Tipo.NO_CROSS -> {
                LogRota.registrarPasso(context, "SEM CRUZ", tela)
                "SEM CRUZ"
            }
        }
    }

    private fun clicarComDeslocamento(
        tela: Bitmap, x0: Int, y0: Int, x1: Int, y1: Int,
        alvoAbsX: Float, alvoAbsY: Float, pinoId: Int,
        context: Context, tocar: (Float, Float) -> Unit
    ): Pair<Float, Float> {
        val escala = tela.width / 2460f
        val r = 6f * escala
        val idx = tentativaClique++
        val ciclo = idx / 16
        val pos = idx % 16
        val raio = r * (1 + ciclo).coerceAtMost(4)
        val (dx, dy) = when (pos) {
            0 -> Pair(0f, 0f)
            1 -> Pair(raio, 0f)
            2 -> Pair(-raio, 0f)
            3 -> Pair(0f, raio)
            4 -> Pair(0f, -raio)
            5 -> Pair(raio, raio)
            6 -> Pair(-raio, -raio)
            7 -> Pair(raio, -raio)
            8 -> Pair(-raio, raio)
            9 -> Pair(2 * raio, 0f)
            10 -> Pair(-2 * raio, 0f)
            11 -> Pair(0f, 2 * raio)
            12 -> Pair(0f, -2 * raio)
            13 -> Pair(2 * raio, 2 * raio)
            14 -> Pair(-2 * raio, -2 * raio)
            15 -> Pair(2 * raio, -2 * raio)
            else -> Pair(-2 * raio, 2 * raio)
        }
        val px = (alvoAbsX + dx).coerceIn(x0 + 4f, x1 - 4f)
        val py = (alvoAbsY + dy).coerceIn(y0 + 4f, y1 - 4f)
        val sx = px.coerceIn(28f, tela.width * 0.985f - 20f)
        val sy = py.coerceIn(28f, tela.height - 28f)
        tocar(sx, sy)
        LogRota.registrarPasso(context, "CLIQUE_CORE pino=#$pinoId tentativa=$idx posFinal=(${sx.toInt()},${sy.toInt()})", tela)
        return Pair(sx, sy)
    }

    fun temMonstro(tela: Bitmap): Boolean = BatalhaEngine.medir(tela).presente
}
