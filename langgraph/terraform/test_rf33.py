"""RF-33 sin red. El doble simula el aborto, no sustituye la prueba en Atlas."""
from contextlib import contextmanager
from copy import deepcopy
from datetime import datetime
from types import SimpleNamespace
from unittest import TestCase
from unittest.mock import MagicMock, patch

from bson import BSON
from bson.int64 import Int64

import prepare


COLLECTIONS = ('customer_memory', 'agent_execution', 'session_event', 'session')


class Database:
    def __init__(self):
        self.client = self
        self.rows = {name: {} for name in COLLECTIONS}
        self.transactions = []
        self.writes = None
        self.rollback = True
        self.fail_at = None

    @contextmanager
    def start_session(self):
        yield self

    @contextmanager
    def start_transaction(self):
        before = deepcopy(self.rows)
        self.writes = []
        try:
            yield
        except Exception:
            self.transactions.append(('abort', self.writes))
            if self.rollback:
                self.rows = before
            raise
        else:
            self.transactions.append(('commit', self.writes))
        finally:
            self.writes = None

    def __getitem__(self, name):
        def insert_one(row, *, session):
            if session is not self or row['_id'] in self.rows[name]:
                raise ValueError('Colisión de prueba')
            self.rows[name][row['_id']] = deepcopy(row)
            self.writes.append((name, row['_id'], 1))

        def find_one(query, *, session):
            return self.rows[name].get(query['_id'])

        def delete_one(query, *, session):
            if session is not self or self.writes is None:
                raise AssertionError('Borrado fuera de la transacción')
            if self.fail_at == name:
                self.fail_at = None
                raise RuntimeError('Fallo de escritura')
            found = find_one(query, session=session)
            count = 0
            if found is not None and BSON.encode(found) == BSON.encode(query):
                del self.rows[name][query['_id']]
                count = 1
            self.writes.append((name, query['_id'], count))
            return SimpleNamespace(deleted_count=count)

        def find(query, projection=None, *, session):
            if session is not self or self.writes is None:
                raise AssertionError('Consulta fuera de la transacción')
            (field, condition), = query.items()
            for row in self.rows[name].values():
                value = row
                for part in field.split('.'):
                    value = value[part]
                match = value in condition['$in'] if isinstance(condition, dict) else value == condition
                if match:
                    yield {'_id': row['_id']} if projection else deepcopy(row)

        def delete_many(query, *, session):
            selected = list(find(query, session=session))
            count = sum(delete_one(row, session=session).deleted_count for row in selected)
            if not selected:
                self.writes.append((name, None, 0))
            return SimpleNamespace(deleted_count=count)

        return SimpleNamespace(insert_one=insert_one, find_one=find_one, delete_one=delete_one,
                               find=find, delete_many=delete_many)


class RemovalTest(TestCase):
    def setUp(self):
        client = patch.object(prepare, 'MongoClient', side_effect=AssertionError('Sin red'))
        client.start()
        self.addCleanup(client.stop)
        self.db = Database()
        # Documentos preexistentes fuera del ensayo, incluso con el mismo nombre de operador.
        for name, row in prepare._removal_fixture(Int64(7)).items():
            self.db.rows[name][row['_id']] = row
        self.before = deepcopy(self.db.rows)

    def test_preparacion_automatica_antes_de_la_marca_y_verificacion_sin_borrado(self):
        spec = prepare.manifest()
        dest = MagicMock()
        collections = {name: MagicMock() for name in spec}
        existing = set()
        dest.list_collection_names.side_effect = lambda: list(existing)
        dest.__getitem__.side_effect = collections.__getitem__

        def create(name, **opts):
            existing.add(name)
            return collections[name]

        dest.create_collection.side_effect = create
        for name, col in collections.items():
            col.options.return_value = spec[name]['options']
            col.list_indexes.return_value = [{}, *spec[name]['indexes']]
            col.find.return_value.sort.return_value = []
            col.list_search_indexes.return_value = spec[name]['search']
        collections['policy'].find_one.return_value = {'metadata':{'expiration_date':'2001-01-01'}}
        with patch.object(prepare, 'HERE') as root, patch.object(prepare, 'validar_corte'), \
             patch.object(prepare, 'os', SimpleNamespace(environ={'OLA10_CLUSTER_ID':'local'})), \
             patch.object(prepare, 'customer_removal') as removal, patch.object(prepare, 'inspect_indexes') as inspect:
            marker = root.parents[1] / 'target/ola10-copia-local.txt'
            marker.exists.return_value = False
            removal.side_effect = ValueError('RF-33')
            with self.assertRaisesRegex(ValueError, 'RF-33'):
                prepare.copy({}, dest, spec)
            removal.assert_called_once_with(dest)
            marker.write_text.assert_not_called()
            inspect.assert_not_called()
            removal.reset_mock()
            removal.side_effect = None
            # Ya existen las colecciones, pero falta la marca de éxito.
            prepare.copy({}, dest, spec)
            removal.assert_called_once_with(dest)
            marker.write_text.assert_called_once()
            marker.exists.return_value = True
            prepare.copy({}, dest, spec)
            prepare.verify_existing(dest, spec)
            removal.assert_called_once_with(dest)
            inspect.assert_called_with(dest, spec, verify=True)

    def test_aborto_cuatro_colecciones_repeticion_y_aislamiento(self):
        prepare.customer_removal(self.db)
        self.assertEqual(self.before, self.db.rows)
        self.assertEqual([status for status, _ in self.db.transactions],
                         ['commit', 'abort', 'commit', 'commit', 'commit'])
        inserted, aborted, removed, repeated, cleanup = [ops for _, ops in self.db.transactions]
        self.assertEqual([name for name, _, _ in inserted], list(COLLECTIONS) * 3)
        self.assertEqual(aborted, removed[:4])
        self.assertCountEqual(removed, inserted[:8])
        self.assertEqual(repeated, [(name, None, 0) for name in COLLECTIONS])
        self.assertEqual(cleanup, [(name, key, 0) for name, key, _ in inserted[:8]] + inserted[8:])

    def test_no_borra_una_sesion_preexistente_del_mismo_cliente(self):
        # Forzar la colisión solo en el ID de cliente, nunca en los UUID.
        new_id = prepare.uuid.uuid4
        first = [SimpleNamespace(int=6)]
        with patch.object(prepare.uuid, 'uuid4', side_effect=lambda: first.pop() if first else new_id()):
            with self.assertRaisesRegex(ValueError, 'RF-33: selección inesperada'):
                prepare.customer_removal(self.db)
        self.assertEqual(self.before, self.db.rows)
        self.assertEqual(self.db.transactions[1], ('abort', []))

    def test_rechaza_aborto_sin_reversion(self):
        self.db.rollback = False
        with self.assertRaisesRegex(ValueError, 'RF-33.*customer_memory'):
            prepare.customer_removal(self.db)
        self.assertEqual(self.before, self.db.rows)

    def test_un_fallo_real_no_se_confunde_con_el_aborto_inducido(self):
        self.db.fail_at = 'agent_execution'
        with self.assertRaisesRegex(RuntimeError, 'Fallo de escritura'):
            prepare.customer_removal(self.db)
        self.assertEqual(self.before, self.db.rows)

    def test_detecta_cambio_del_testigo_y_no_borra_el_reemplazo(self):
        begin = self.db.start_transaction
        replacement = None

        @contextmanager
        def change_control():
            nonlocal replacement
            with begin():
                yield
            if len(self.db.transactions) == 3:  # Tras el primer borrado confirmado.
                sessions = self.db.rows['session']
                key, = sessions.keys() - self.before['session'].keys()
                replacement = sessions[key] = dict(sessions[key], metadata={'principal_name':'otro'})

        with patch.object(self.db, 'start_transaction', change_control):
            with self.assertRaisesRegex(ValueError, 'RF-33.*session'):
                prepare.customer_removal(self.db)
        self.before['session'][replacement['_id']] = replacement
        self.assertEqual(self.before, self.db.rows)

    def test_colision_al_insertar_no_autoriza_limpiar(self):
        rows = prepare._removal_fixture(Int64(9))
        rows['session'] = next(iter(self.before['session'].values()))
        with patch.object(prepare, '_removal_fixture', return_value=rows):
            with self.assertRaisesRegex(ValueError, 'Colisión'):
                prepare.customer_removal(self.db)
        self.assertEqual(self.before, self.db.rows)
        self.assertEqual(len(self.db.transactions), 1)

    def test_documentos_contra_manifest_de_atlas(self):
        spec = prepare.manifest()
        rows = prepare._removal_fixture(Int64(9))
        session = rows['session']
        memory = rows['customer_memory']['metadata']
        run = rows['agent_execution']
        event = rows['session_event']
        for name, row in rows.items():
            with self.subTest(collection=name):
                BSON.encode(row)
                validator = spec[name]['options']['validator']
                if name == 'agent_execution':
                    schema, engine, state = validator['$and']
                    self.assertIn({'engine': run['engine'], 'protocol': {'$exists': False}}, engine['$or'])
                    self.assertNotIn('protocol', run)
                    self.assertIn({k:run[k] for k in ('active', 'status', 'outcome')}, state['$or'])
                else:
                    schema = validator
                self.check_fields(row, schema['$jsonSchema'])
        self.assertEqual(memory['kind'], 'summary')
        self.assertNotIn('key', memory)
        self.assertEqual(memory['customer_id'], session['metadata']['customer_id'])
        self.assertEqual(event['metadata']['turn_id'], run['turn_id'])
        for linked in (memory, event, run):
            self.assertEqual(linked['session_id'], session['_id'])
            self.assertEqual(linked['expires_at'], session['expires_at'])

    def check_fields(self, value, schema):
        types = {'object':dict, 'long':Int64, 'date':datetime, 'array':list,
                 'string':str, 'bool':bool, 'double':float}
        if 'bsonType' in schema:
            self.assertIs(type(value), types[schema['bsonType']])
        if 'enum' in schema:
            self.assertIn(value, schema['enum'])
        if 'pattern' in schema:
            self.assertRegex(value, schema['pattern'])
        if 'minimum' in schema:
            self.assertGreaterEqual(value, schema['minimum'])
        if isinstance(value, str):
            self.assertGreaterEqual(len(value), schema.get('minLength', 0))
        if isinstance(value, dict):
            self.assertTrue(set(schema.get('required', ())) <= value.keys())
            for key, item in value.items():
                self.check_fields(item, schema['properties'][key])
        if isinstance(value, list):
            self.assertLessEqual(schema['minItems'], len(value))
            self.assertLessEqual(len(value), schema['maxItems'])
            for item in value:
                self.check_fields(item, schema['items'])
