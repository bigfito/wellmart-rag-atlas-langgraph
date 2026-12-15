"""RF-33 sin red. El doble simula el aborto, no sustituye la prueba en Atlas."""
from contextlib import contextmanager, redirect_stdout
from copy import deepcopy
from datetime import datetime
from io import StringIO
import json
from types import SimpleNamespace
from unittest import TestCase
from unittest.mock import MagicMock, patch

from bson import BSON
from bson.int64 import Int64

import prepare
import operator10b as op


COLLECTIONS = ('customer_memory', 'agent_execution', 'session_event', 'session')


class Database:
    def __init__(self):
        self.client = self
        self.rows = {name: {} for name in COLLECTIONS}
        self.transactions = []
        self.writes = None
        self.rollback = True
        self.fail_at = None

    def list_collection_names(self):
        return list(self.rows)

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

        def find_one(query, projection=None, *, session):
            if isinstance(query.get('_id'), str):
                return self.rows[name].get(query['_id'])
            return next(find(query, projection, session=session), None)

        def delete_one(query, *, session):
            if session is not self or self.writes is None:
                raise AssertionError('Borrado fuera de la transacción')
            if self.fail_at == name:
                self.fail_at = None
                raise RuntimeError('Fallo de escritura')
            found = find_one(query, session=session)
            count = 0
            if found is not None and all(found.get(k) == v for k, v in query.items()):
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
                    value = value.get(part)
                match = value in condition['$in'] if isinstance(condition, dict) else value == condition
                if match:
                    yield {'_id': row['_id']} if projection else deepcopy(row)

        def delete_many(query, *, session):
            selected = list(find(query, session=session))
            count = sum(delete_one(row, session=session).deleted_count for row in selected)
            if not selected:
                self.writes.append((name, None, 0))
            return SimpleNamespace(deleted_count=count)

        def count_documents(query, **options):
            if query == {'active': True} and name == 'agent_execution':
                return sum(row['active'] for row in self.rows[name].values())
            if query != {}:
                raise AssertionError('Filtro inesperado')
            return len(self.rows[name])

        return SimpleNamespace(insert_one=insert_one, find_one=find_one, delete_one=delete_one,
                               find=find, delete_many=delete_many, count_documents=count_documents)


class RemovalTest(TestCase):
    def setUp(self):
        client = patch.object(prepare, 'MongoClient', side_effect=AssertionError('Sin red'))
        client.start()
        self.addCleanup(client.stop)
        self.db = Database()
        # Documentos preexistentes fuera del ensayo.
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
                         ['commit', 'abort', 'commit', 'commit', 'commit', 'commit'])
        inserted, aborted, removed, repeated, cleanup, final = [ops for _, ops in self.db.transactions]
        self.assertEqual(final, [])
        self.assertEqual([name for name, _, _ in inserted], list(COLLECTIONS) * 3)
        self.assertEqual(aborted, removed[:4])
        self.assertCountEqual(removed, inserted[:8])
        self.assertEqual(repeated, [(name, None, 0) for name in COLLECTIONS])
        self.assertEqual(cleanup, inserted[8:])

    def test_no_borra_una_sesion_preexistente_del_mismo_cliente(self):
        # Forzar la colisión solo en el ID de cliente, nunca en los UUID.
        new_id = prepare.uuid.uuid4
        first = [SimpleNamespace(int=0)]
        next(iter(self.db.rows['session'].values()))['metadata']['customer_id'] = Int64(2**62)
        self.before = deepcopy(self.db.rows)
        with patch.object(prepare.uuid, 'uuid4', side_effect=lambda: first.pop() if first else new_id()):
            with self.assertRaisesRegex(ValueError, 'RF-33: selección inesperada'):
                prepare.customer_removal(self.db)
        self.assertEqual(self.before, self.db.rows)
        self.assertEqual(self.db.transactions, [('abort', [])])

    def test_colision_del_testigo_con_memoria_huerfana(self):
        memory = next(iter(self.db.rows['customer_memory'].values()))
        memory['metadata']['customer_id'] = Int64(2**62 + 1)
        before = deepcopy(self.db.rows)
        new_id = prepare.uuid.uuid4
        with patch.object(prepare.uuid, 'uuid4', side_effect=[SimpleNamespace(int=0),
                                                              *(new_id() for _ in range(15))]):
            with self.assertRaisesRegex(ValueError, 'RF-33.*customer_memory'):
                prepare.customer_removal(self.db)
        self.assertEqual(before, self.db.rows)
        self.assertEqual(self.db.transactions, [('abort', [])])

    def test_rechaza_plan_amplio_antes_de_escribir(self):
        plan = json.loads(prepare.subprocess.check_output(
            ['node', str(prepare.HERE/'modelo.cjs'), '--rf33'], env=prepare.PUBLIC_ENV))
        plan['deletes'][0][2] = {}
        with patch.object(prepare.subprocess, 'check_output', return_value=json.dumps(plan)):
            with self.assertRaisesRegex(ValueError, 'RF-33: plan'):
                prepare.customer_removal(self.db)
        self.assertEqual(self.db.transactions, [])

    def test_rechaza_aborto_sin_reversion(self):
        self.db.rollback = False
        with self.assertRaisesRegex(ValueError, 'RF-33.*customer_memory'):
            prepare.customer_removal(self.db)
        self.assertEqual(self.before, self.db.rows)

    def test_evento_ajeno_insertado_entre_transacciones_impide_todo_borrado_del_plan(self):
        begin = self.db.start_transaction

        @contextmanager
        def concurrent():
            with begin():
                yield
            if len(self.db.transactions) == 1:
                sid = self.db.transactions[0][1][3][1]
                row = dict(next(iter(self.before['session_event'].values())),
                           _id='ajeno', seq=Int64(2), session_id=sid)
                self.db.rows['session_event']['ajeno'] = row
                self.before['session_event']['ajeno'] = row

        with patch.object(self.db, 'start_transaction', concurrent):
            with self.assertRaisesRegex(ValueError, 'RF-33.*session_event'):
                prepare.customer_removal(self.db)
        self.assertEqual(self.db.transactions[1], ('abort', []))
        self.assertEqual(self.db.rows, self.before)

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
                replacement = sessions[key] = dict(sessions[key], adicional=True)

        with patch.object(self.db, 'start_transaction', change_control):
            with self.assertRaisesRegex(ValueError, 'RF-33.*session'):
                prepare.customer_removal(self.db)
        self.before['session'][replacement['_id']] = replacement
        self.assertEqual(self.before, self.db.rows)

    def test_colision_de_uuid_antes_de_insertar(self):
        fixtures = [prepare._removal_fixture(Int64(9)) for _ in range(3)]
        fixtures[1]['session_event']['_id'] = next(iter(self.before['session_event']))
        with patch.object(prepare, '_removal_fixture', side_effect=fixtures):
            with self.assertRaisesRegex(ValueError, 'RF-33.*session_event'):
                prepare.customer_removal(self.db)
        self.assertEqual(self.before, self.db.rows)
        self.assertEqual(self.db.transactions, [('abort', [])])

    def test_colision_durante_insercion_revierte_sin_limpiar(self):
        original = Database.__getitem__

        def collision(db, name):
            collection = original(db, name)
            if name == 'session':
                collection.insert_one = MagicMock(side_effect=ValueError('Colisión'))
            return collection

        with patch.object(Database, '__getitem__', collision):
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


class EntryTest(TestCase):
    def setUp(self):
        self.db = Database()
        for name, row in prepare._removal_fixture(Int64(7)).items():
            self.db.rows[name][row['_id']] = row
        for name in ('USUARIO', 'faq', 'policy'):
            self.db.rows[name] = {'previo': {'_id': 'previo'}}
        self.before = deepcopy(self.db.rows)
        self.config = dict(project_id=op.PROJECT_ID, name=op.CLUSTER, cluster_id='a'*24,
                           host='bigcluster-langgraph.prueba.mongodb.net', ensayo='ola10-'+'1'*20)
        self.env = dict(OLA10_PROJECT_ID=op.PROJECT_ID, OLA10_CLUSTER_ID=self.config['cluster_id'],
                        OLA10_HOST=self.config['host'], TF_VAR_setup_password='simulado')
        self.enterContext(patch.object(prepare, 'os', SimpleNamespace(environ=self.env)))
        self.enterContext(patch.object(prepare.sys, 'argv', ['prepare.py', '--rf33']))
        self.client = self.enterContext(patch.object(prepare, 'MongoClient'))
        self.client.return_value.__enter__.return_value = {'wellmart': self.db}
        self.binding = self.enterContext(patch.object(op, 'read_binding', return_value=dict(self.config)))
        self.electable = dict(node_count=3, instance_size='M20')
        region = dict(provider_name='GCP', region_name='CENTRAL_US', electable_specs=self.electable,
                      auto_scaling=dict(disk_gb_enabled=True, compute_enabled=False))
        resources = dict.fromkeys(op.RESOURCES)
        resources[op.ADDRESS] = dict(self.config, tags={op.TAG: self.config['ensayo']},
                                     replication_specs=[dict(region_configs=[region])])
        self.enterContext(patch.object(op, 'local_resources', return_value=resources))
        for function in ('corpus', 'manifest', 'copy', 'inspect_indexes', 'verify_existing'):
            self.enterContext(patch.object(prepare, function, side_effect=AssertionError(function)))
        self.write = self.enterContext(patch.object(prepare.Path, 'write_text', side_effect=AssertionError))
        local = prepare.subprocess.check_output

        def output(args, **kwargs):
            self.assertFalse(set(self.env).intersection(kwargs['env']))
            if args == ['terraform', 'output', '-json', 'destino']:
                self.assertEqual(kwargs['cwd'], prepare.HERE)
                return json.dumps(self.config)
            self.assertEqual(args, ['node', str(prepare.HERE/'modelo.cjs'), '--rf33'])
            return local(args, **kwargs)

        self.enterContext(patch.object(prepare.subprocess, 'check_output', side_effect=output))
        self.stdout = self.enterContext(redirect_stdout(StringIO()))

    def test_solo_rf33_sobre_datos_previos_y_salida_agregada(self):
        prepare.main()
        self.client.assert_called_once_with('mongodb+srv://'+self.config['host'], username='ola10_setup',
                                            password='simulado', authSource='admin',
                                            serverSelectionTimeoutMS=15000, timeoutMS=45000)
        self.assertNotIn('TF_VAR_setup_password', self.env)
        self.assertEqual(self.binding.call_count, 2)
        self.assertEqual(self.before, self.db.rows)
        self.assertEqual(len(self.db.transactions[0][1]), 12)
        self.write.assert_not_called()
        counts = dict.fromkeys(self.before, 1)
        counts['active'] = 0
        self.assertEqual(json.loads(self.stdout.getvalue()), {'rf33':'OK', 'before':counts, 'after':counts})

    def test_identidad_incorrecta_o_m10_no_conectan(self):
        for key in ('OLA10_PROJECT_ID', 'OLA10_CLUSTER_ID', 'OLA10_HOST'):
            with self.subTest(key=key), patch.dict(self.env, {key: 'otro'}):
                with self.assertRaisesRegex(ValueError, 'destino'):
                    prepare.provision()
        with patch.dict(self.binding.return_value, ensayo='otro'):
            with self.assertRaisesRegex(ValueError, 'vínculo'):
                prepare.provision()
        self.electable['instance_size'] = 'M10'
        with self.assertRaisesRegex(ValueError, 'M20'):
            prepare.provision()
        self.client.assert_not_called()

    def test_modo_combinado_no_conecta(self):
        prepare.sys.argv.append('--prepare-empty-atlas')
        with self.assertRaises(SystemExit):
            prepare.main()
        self.client.assert_not_called()

    def test_sin_credencial_no_conecta(self):
        self.env['TF_VAR_setup_password'] = ''
        with self.assertRaisesRegex(ValueError, 'credencial'):
            prepare.provision()
        self.client.assert_not_called()

    def test_coleccion_ausente_no_se_crea(self):
        del self.db.rows['session_event']
        with self.assertRaisesRegex(ValueError, 'inventario'):
            prepare.provision()
        self.assertEqual(self.db.transactions, [])

    def test_actividad_impide_escrituras(self):
        next(iter(self.db.rows['agent_execution'].values()))['active'] = True
        with self.assertRaisesRegex(ValueError, 'activas'):
            prepare.provision()
        self.assertEqual(self.db.transactions, [])

    def test_cambio_de_inventario_no_se_repara_ni_se_declara_exito(self):
        removal = prepare.customer_removal

        def concurrent(db):
            removal(db)
            db.rows['USUARIO']['nuevo'] = {'_id': 'nuevo'}

        with patch.object(prepare, 'customer_removal', concurrent):
            with self.assertRaisesRegex(ValueError, 'inventario'):
                prepare.provision()
        self.assertIn('nuevo', self.db.rows['USUARIO'])
        self.assertEqual(self.stdout.getvalue(), '')

    def test_cambio_de_vinculo_posterior_invalida_el_resultado(self):
        self.binding.side_effect = [self.config, dict(self.config, cluster_id='b'*24)]
        with self.assertRaisesRegex(ValueError, 'vínculo'):
            prepare.provision()
        self.assertEqual(self.db.rows, self.before)

    def test_error_sin_detalles_privados(self):
        self.client.side_effect = RuntimeError('información privada simulada')
        with self.assertRaises(SystemExit) as error:
            prepare.main()
        self.assertEqual(str(error.exception), 'RF-33: fallo de validación o ejecución')
        self.assertEqual(self.stdout.getvalue(), '')
