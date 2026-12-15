"""Verifica el corte original sin leer el entorno del proyecto hermano ni abrir Atlas."""
from unittest import TestCase, main
from unittest.mock import patch, Mock
import json
import os
import sys

import prepare


class CorpusTest(TestCase):
    @classmethod
    def setUpClass(cls):
        with patch.object(prepare, "MongoClient", side_effect=AssertionError("Sin red")):
            cls.docs = prepare.corpus()

    def test_corte(self):
        self.assertEqual([87,227], [len(self.docs[k]) for k in ("faq","policy")])
        prepare.validar_corte(self.docs)

    def test_rechaza_cambios_y_ausencias(self):
        for key in ("faq","policy"):
            rows = self.docs[key]
            with self.assertRaises(ValueError):
                prepare.validar_corte({**self.docs,key:rows[:-1]})
            with self.assertRaises(ValueError):
                prepare.validar_corte({**self.docs,key:[dict(rows[0], content="cambio"),*rows[1:]]})

    def test_verificacion_de_cambio_de_nivel(self):
        class Database(dict):
            def list_collection_names(self):
                return list(self)

        spec=prepare.manifest()
        dest=Database({name:Mock(spec=['list_indexes','find','find_one']) for name in spec})
        for name,model in spec.items():
            dest[name].list_indexes.return_value=[{},*model['indexes']]
        for name,docs in self.docs.items():
            dest[name].find.return_value.sort.return_value=docs
        dest['policy'].find_one.return_value={'metadata':{'expiration_date':'2001-01-01'}}
        with patch.object(prepare,'inspect_indexes') as check:
            prepare.verify_existing(dest,spec)
            check.assert_called_once_with(dest,spec,verify=True)
            dest['policy'].find_one.return_value=None
            with self.assertRaisesRegex(ValueError,'Control de vigencia'):
                prepare.verify_existing(dest,spec)
            dest['faq'].find.return_value.sort.return_value=self.docs['faq'][:-1]
            with self.assertRaisesRegex(ValueError,'difiere'):
                prepare.verify_existing(dest,spec)
            check.assert_called_once()

    def test_fallo_antes_de_conectar(self):
        dst = dict(project_id="p", cluster_id="c", name=prepare.TARGET,
                   host="bigcluster-langgraph.ensayo.mongodb.net")
        env = dict(OLA10_PROJECT_ID="p", OLA10_CLUSTER_ID="c", OLA10_HOST=dst["host"],
                   TF_VAR_setup_password="")
        with patch.dict(os.environ, env, clear=True), patch.object(sys,"argv",["prepare.py","--prepare-empty-atlas"]), \
             patch.object(prepare.subprocess,"check_output",return_value=json.dumps(dst)), \
             patch.object(prepare,"corpus",side_effect=ValueError("corte")), \
             patch.object(prepare,"MongoClient") as cliente:
            with self.assertRaisesRegex(ValueError,"corte"):
                prepare.provision()
            cliente.assert_not_called()


if __name__=="__main__":
    main()
