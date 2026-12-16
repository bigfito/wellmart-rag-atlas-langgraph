"""Controles locales del historial sin abrir navegador ni conexiones."""
from contextlib import nullcontext
from unittest import TestCase
from unittest.mock import Mock, call, patch

from langgraph import demo_clientes as clientes


class HistorialAtlasTest(TestCase):
    def setUp(self):
        self.r = {}
        self.demo = clientes.Recorrido(Mock(), "http://localhost", Mock(), self.r)
        self.demo.sid = "pedido"
        self.sesion = {"metadata": {"title": "Devolución por paquetería"}}
        self.demo.db.session.find_one.return_value = self.sesion
        self.page = self.demo.page.context.new_page.return_value
        self.resultado = Mock()
        self.resultado.is_visible.return_value = True
        self.resultado.inner_text.return_value = self.sesion["metadata"]["title"]
        self.campos = {
            "#consulta-historial": Mock(),
            "#tipo-historial": Mock(),
            "#tamano-historial": Mock(),
            '.historial-busqueda button[type="submit"]': Mock(),
            ".historial-panel .alert": Mock(),
            "#lista-titulo": Mock(),
            '.historial-lista a[href="/historial/aprobacion"] > span:first-child': self.resultado,
        }
        self.page.locator.side_effect = self.campos.__getitem__
        self.campos[".historial-panel .alert"].count.return_value = 0
        self.campos["#lista-titulo"].inner_text.return_value = "Resultados de la búsqueda"
        self.campos["#consulta-historial"].input_value.return_value = self.sesion["metadata"]["title"]
        tipo = self.campos["#tipo-historial"]
        tipo.input_value.side_effect = lambda: tipo.select_option.call_args.args[0]

    def probar(self):
        clientes.probar_historial(self.demo, "aprobacion", "operador")
        self.demo.page.context.new_page.assert_called_once_with()
        self.page.close.assert_called_once_with()
        self.demo.page.goto.assert_not_called()
        self.assertTrue(all(type(v) is (int if k.startswith("ms_") else bool) for k, v in self.r.items()))

    def test_ambos_modos_reintentan_solo_resultados_de_la_aprobacion(self):
        self.resultado.is_visible.side_effect = [False, True, False, True]
        with patch.object(clientes.time, "sleep") as pausa:
            self.probar()
        self.demo.db.session.find_one.assert_called_once_with(
            {"_id": "aprobacion", "metadata.customer_id": 2, "metadata.principal_name": "operador"},
            {"metadata.title": 1, "title_embedding": 1})
        self.assertEqual(self.page.goto.call_args_list, [call("http://localhost/historial")] * 2)
        self.assertEqual(self.campos["#consulta-historial"].fill.call_args_list,
                         [call("Devolución por paquetería")] * 2)
        self.assertEqual(self.campos["#tipo-historial"].select_option.call_args_list,
                         [call("semantica"), call("hibrida")])
        self.assertEqual(self.campos['.historial-busqueda button[type="submit"]'].click.call_count, 2)
        self.assertEqual(pausa.call_count, 2)
        self.assertEqual(self.page.reload.call_count, 2)
        self.assertTrue(self.r["historial_autoembed"])
        for tipo in ("semantica", "hibrida"):
            self.assertTrue(self.r["historial_" + tipo])
            self.assertGreaterEqual(self.r["ms_historial_" + tipo], 0)

    def test_lista_inicial_y_aviso_vectorial_no_acreditan_resultados(self):
        self.campos[".historial-panel .alert"].count.side_effect = [0, 1]
        self.campos["#lista-titulo"].inner_text.return_value = "Conversaciones"
        self.probar()
        self.assertFalse(self.r["historial_semantica"])
        self.assertFalse(self.r["historial_hibrida"])
        self.page.reload.assert_not_called()

    def test_titulo_vacio_no_abre_una_busqueda_sin_filtro(self):
        self.sesion["metadata"]["title"] = "  "
        clientes.probar_historial(self.demo, "aprobacion", "operador")
        self.demo.page.context.new_page.assert_not_called()
        self.assertFalse(self.r["historial_semantica"])
        self.assertFalse(self.r["historial_hibrida"])

    def test_ausencia_del_enlace_exacto_agota_el_plazo_sin_bloquear_hibrida(self):
        self.resultado.is_visible.side_effect = [False, False, True]
        with patch.object(clientes, "time") as reloj:
            # La primera recarga consume el resto del plazo de la búsqueda semántica.
            reloj.monotonic.side_effect = lambda: 30 * self.page.reload.call_count
            self.probar()
        self.page.reload.assert_called_once()
        self.assertFalse(self.r["historial_semantica"])
        self.assertTrue(self.r["historial_hibrida"])
        self.assertEqual(self.r["ms_historial_semantica"], 30000)

    def test_vector_incluso_nulo_y_excepcion_web_quedan_como_fallos(self):
        self.sesion["title_embedding"] = None
        self.page.goto.side_effect = [TimeoutError("detalle privado"), None]
        self.probar()
        self.assertFalse(self.r["historial_autoembed"])
        self.assertFalse(self.r["historial_semantica"])
        self.assertTrue(self.r["historial_hibrida"])

    def test_fallo_de_historial_se_exige_despues_de_ambos_pedidos(self):
        db = self.demo.db
        db.customer_memory.count_documents.return_value = 0
        db.USUARIO.count_documents.return_value = 1
        self.r.update(turnos=3, cierres=3)
        memoria = {"metadata": {"approved_at": 1, "last_used_at": 2, "expires_at": 3}}
        orden = []
        self.demo.propio = lambda mid: orden.append("propio")
        self.demo.ajeno = lambda: orden.append("ajeno")

        def descarte(db, otro, login, url):
            otro.update(turnos=1, cierres=1)
            return "descarte"

        def fallo(*args):
            orden.append(args[0]["_id"])
            raise TimeoutError()

        db.session.find_one.side_effect = fallo
        with patch.object(clientes, "control_descarte", descarte), \
                patch.object(clientes, "navegador", return_value=nullcontext((self.demo, "operador"))), \
                patch.object(clientes, "preferencia_temporal", return_value=nullcontext(("aprobacion", "m"))), \
                patch.object(clientes, "memoria_propia", return_value=memoria), \
                patch.object(clientes, "esperar_indexacion", return_value=1), \
                patch.object(clientes, "cotejar") as cotejar, self.assertRaisesRegex(RuntimeError, "Revisar controles"):
            clientes.ejecutar(db, self.r, Mock(), self.demo.url)
        self.assertEqual(orden, ["propio", "aprobacion", "ajeno"])
        cotejar.assert_called_once()
        self.assertTrue(self.r["estado_inicial"])
