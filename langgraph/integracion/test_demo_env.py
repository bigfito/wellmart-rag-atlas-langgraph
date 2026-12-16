"""Pruebas del arranque local, sin abrir la red ni crear archivos de credenciales."""
import os
from unittest import TestCase
from unittest.mock import Mock, patch

from langgraph import demo_env as cfg, demo_local as demo


class ConfiguracionLocal(TestCase):
    def test_jvm_aislada_recibe_ruta_absoluta_de_la_prueba_del_canal(self):
        with patch.object(demo.s, "java_cmd", return_value=["java", "-cp", "clases", "AplicacionLocal"]), \
                patch.object(demo.subprocess, "Popen", side_effect=OSError("sin iniciar")) as iniciar, \
                self.assertRaisesRegex(OSError, "sin iniciar"):
            with demo.web({}, b""):
                self.fail()
        self.assertEqual(iniciar.call_args.kwargs["cwd"], demo.ROOT / "target")
        ruta = (demo.ROOT / "langgraph/servicio/pedido.json").resolve(strict=True)
        self.assertEqual(iniciar.call_args.args[0][1], f"-Dwellmart.ensayo.pedido={ruta}")

    def setUp(self):
        self.ruta = Mock()
        self.ruta.read_text.return_value = (
            "SPRING_PROFILES_ACTIVE=atlas,ola10\nWELLMART_ORQUESTACION_MOTOR=langgraph\n"
            "WELLMART_ATLAS_HOST=bigcluster-langgraph.example.mongodb.net\n"
            "MONGODB_ATLAS_USERNAME=wellmart_app\n"
            "MONGODB_ATLAS_PASSWORD=ejemplo%40%2B%25\n"
            "ANTHROPIC_API_KEY=prueba\nMONGODB_ATLAS_SETUP_PASSWORD=solo-prueba\n"
            "WELLMART_DEMO_PASSWORD=simulada\n"
        )

    def test_roles_independientes_y_uri_codificada_una_vez(self):
        datos = cfg.leer(self.ruta)
        self.assertNotIn("MONGODB_ATLAS_SETUP_PASSWORD", datos)
        self.assertEqual(datos["MONGODB_ATLAS_PASSWORD"], "ejemplo@+%")
        with patch.object(demo.s, "java_env", return_value={"POSTGRES_COPILOT_PASSWORD": "simulada"}):
            env = demo.entorno_java(datos["WELLMART_ATLAS_HOST"], datos["MONGODB_ATLAS_PASSWORD"], "prueba")
        self.assertIn("wellmart_app:ejemplo%40%2B%25@", env["MONGODB_ATLAS_URI"])
        self.assertNotIn("WELLMART_DEMO_PASSWORD", env)
        self.assertNotIn("MONGODB_ATLAS_SETUP_PASSWORD", env)
        self.assertTrue({"MONGODB_ATLAS_PASSWORD", "ANTHROPIC_API_KEY", "WELLMART_DEMO_PASSWORD"}
                        .isdisjoint(cfg.leer(self.ruta, pruebas=True)))

    def test_omitir_campos_opcionales_no_impide_el_arranque(self):
        self.ruta.read_text.return_value = self.ruta.read_text.return_value.split("MONGODB_ATLAS_SETUP_PASSWORD")[0]
        self.assertIn("ANTHROPIC_API_KEY", cfg.leer(self.ruta))
        with self.assertRaisesRegex(ValueError, "MONGODB_ATLAS_SETUP_PASSWORD"):
            cfg.leer(self.ruta, pruebas=True)

    def test_claves_literales_con_caracteres_reservados_se_codifican_al_generar_la_uri(self):
        self.ruta.read_text.return_value = self.ruta.read_text.return_value.replace(
            "ejemplo%40%2B%25", "ejemplo@+%").replace("solo-prueba", "prueba#:/=?+")
        datos = cfg.leer(self.ruta)
        self.assertEqual(datos["MONGODB_ATLAS_PASSWORD"], "ejemplo@+%")
        self.assertEqual(cfg.leer(self.ruta, pruebas=True)["MONGODB_ATLAS_SETUP_PASSWORD"], "prueba#:/=?+")
        with patch.object(demo.s, "java_env", return_value={"POSTGRES_COPILOT_PASSWORD": "simulada"}):
            env = demo.entorno_java(datos["WELLMART_ATLAS_HOST"], datos["MONGODB_ATLAS_PASSWORD"], "prueba")
        self.assertIn("wellmart_app:ejemplo%40%2B%25@", env["MONGODB_ATLAS_URI"])

    def test_rechaza_duplicados_vacios_o_uri_mal_codificada_sin_mostrar_valores(self):
        base = self.ruta.read_text.return_value
        for contenido in (base+"ANTHROPIC_API_KEY=otro\n", base.replace("=prueba", "="),
                          base.replace("%40", "%ff"), base.replace("%40", "%00"),
                          base.replace("ejemplo%40", "mongodb+srv://ejemplo")):
            self.ruta.read_text.return_value = contenido
            with self.assertRaises(ValueError) as exc:
                cfg.leer(self.ruta)
            self.assertNotIn("ejemplo", str(exc.exception))

    def test_rechaza_otro_destino_antes_de_autenticar(self):
        datos = cfg.leer(self.ruta)
        with patch.dict(os.environ, {}, clear=True), patch.object(cfg.operador, "destination",
                return_value={"name": cfg.operador.CLUSTER, "host": "otro.example.mongodb.net"}):
            with self.assertRaisesRegex(ValueError, "M20"):
                cfg.vincular(datos, {})
            self.assertNotIn("OLA10_HOST", os.environ)
