"""Operaciones de la sesión local. La salida se limita a estados y cantidades."""
import base64
from datetime import UTC, datetime
import hashlib
import ipaddress
import tempfile
import json
import os
from pathlib import Path
import re
import subprocess
import sys
from urllib.error import HTTPError
from urllib.request import HTTPRedirectHandler, Request, build_opener

HERE = Path(__file__).resolve().parent
PROJECT_ID = "6b20c24a75683a4de610899e"
BINDING = HERE / ".ola10-destino.json"
ADDRESS = "mongodbatlas_advanced_cluster.ola10"
TAG = "wellmart_ensayo"
PROJECT = "02-PRJ-SA-LANGGRAPH"
CLUSTER = "bigcluster-langgraph"
RESOURCES = {
    "mongodbatlas_advanced_cluster.ola10",
    "mongodbatlas_project_ip_access_list.cliente",
    "mongodbatlas_custom_db_role.app",
    "mongodbatlas_database_user.app",
    "mongodbatlas_database_user.preparacion",
}


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None


def require(condition, status):
    if not condition:
        print("OLA10 " + status)
        raise SystemExit(1)


def identity():
    """Comprueba la cuenta contra la API oficial y obtiene la IP vista por Atlas."""
    base = "https://cloud.mongodb.com/api/"
    opener = build_opener(NoRedirect)
    pair = os.environ["MONGODB_ATLAS_CLIENT_ID"] + ":" + os.environ["MONGODB_ATLAS_CLIENT_SECRET"]
    basic = base64.b64encode(pair.encode()).decode()
    req = Request(base + "oauth/token", data=b"grant_type=client_credentials",
                  headers={"Authorization": "Basic " + basic, "Accept": "application/json"})
    with opener.open(req, timeout=20) as response:
        token = json.load(response)["access_token"]

    def read(path, *, effective=False):
        req = Request(base + "atlas/v2" + path, headers={
            "Authorization": "Bearer " + token, "Accept": "application/vnd.atlas.2025-03-12+json"})
        if effective:
            req.add_header('Use-Effective-Fields-Replication-Specs','true')
        with opener.open(req, timeout=20) as response:
            return json.load(response)

    project_id = os.environ["TF_VAR_project_id"]
    require(project_id == PROJECT_ID, "WRONG_PROJECT")
    project = read("/groups/" + project_id)
    require(project["id"] == project_id and project["name"] == PROJECT, "WRONG_PROJECT")
    ip = ipaddress.IPv4Address(read("")["ipAddress"])
    require(ip.is_global, "INVALID_IP")
    inventory = read('/groups/' + project_id + '/clusters')
    clusters = inventory['results']
    require(len(clusters)<=1 and inventory.get('totalCount',len(clusters))==len(clusters)
            and all(c['name']==CLUSTER and c['groupId']==project_id for c in clusters), 'OTHER_CLUSTER')
    cluster = clusters[0] if clusters else None
    if cluster and cluster['stateName'] in ('IDLE','UPDATING') and sys.argv[1]=='plan':
        target = HERE.parents[1]/'target'
        stamp = datetime.now(UTC).strftime('%Y%m%dT%H%M%SZ')
        extended=(read_binding() or {}).get('nivel')=='M20'
        try:
            path = '/groups/'+project_id+'/processes'
            nodes = read(path)['results']
            primary = next(h for h in nodes if h['typeName']=='REPLICA_PRIMARY')
            process_path = path+'/'+primary['id']
            sampling = '/measurements?granularity=PT1M&period=PT30M'
            samples = series(read(process_path+sampling))
            try:
                partitions = read(process_path+'/disks')['results']
                for part in sorted({d.get('partitionName') for d in partitions}
                                   & {'data','journal','root','logs','swap'}):
                    samples.extend(series(read(process_path+'/disks/'+part+sampling),part.upper()+'_'))
            except (HTTPError, KeyError, TypeError):
                cluster['diagnosis']='NO_DISK'
            if samples:
                (target/f'ola10-metricas-{stamp}.json').write_text(
                    json.dumps(samples,ensure_ascii=True,indent=1)+'\n',encoding='ascii')
                if extended:
                    try:
                        # Contrastar la memoria en las tres réplicas sin almacenar sus nombres.
                        members=[]
                        for node in nodes:
                            role=node['typeName']
                            if role not in ('REPLICA_PRIMARY','REPLICA_SECONDARY'):
                                continue
                            metrics=samples if node==primary else series(read(path+'/'+node['id']+sampling))
                            members.append(dict(role=role,metrics={m['name']:m['points'][-1] for m in metrics
                                if m['name'] in ('SYSTEM_MEMORY_USED','SYSTEM_MEMORY_AVAILABLE','SWAP_USAGE_USED',
                                                 'SYSTEM_NORMALIZED_CPU_IOWAIT','FTS_PROCESS_RESIDENT_MEMORY')}))
                        (target/f'ola10-replica-{stamp}.json').write_text(
                            json.dumps(members,indent=1)+'\n',encoding='ascii')
                    except (OSError,KeyError,ValueError,TypeError):
                        cluster['diagnosis']='NO_REPLICA'
            else:
                cluster['diagnosis']='NO_METRICS'
        except HTTPError as exc:
            cluster['diagnosis']='NO_METRICS_HTTP_'+str(exc.code)
        except (OSError,KeyError,StopIteration,ValueError,TypeError) as exc:
            cluster['diagnosis']='NO_METRICS_'+type(exc).__name__.upper()
        if extended:
            inspect_resize(read,cluster,target,stamp)
    return str(ip), cluster


def inspect_resize(read,cluster,target,stamp):
    project_id=cluster['groupId']
    info=[cluster.get('diagnosis','')]
    try:
        status=read('/groups/'+project_id+'/clusters/'+CLUSTER+'/status')['changeStatus']
        if status in ('PENDING','APPLIED'):
            info.append('STATUS_'+status)
    except (OSError,KeyError,ValueError,TypeError):
        info.append('NO_STATUS')
    try:
        detail=read('/groups/'+project_id+'/clusters/'+CLUSTER,effective=True)
        require(detail['id']==cluster['id'],'WRONG_CLUSTER')
        info.append(capacity(detail))
    except (OSError,KeyError,ValueError,TypeError,IndexError):
        info.append('NO_CAPACITY')
    try:
        events=read('/groups/'+project_id+'/events?itemsPerPage=100')
        (target/f'ola10-eventos-{stamp}.json').write_text(
            json.dumps(cluster_events(events,cluster),indent=1)+'\n',encoding='ascii')
    except (OSError,KeyError,ValueError,TypeError):
        info.append('NO_EVENTS')
    cluster['diagnosis']=' '.join(filter(None,info))


def capacity(detail):
    labels=[]
    for field,label in [('replicationSpecs','SPEC'),('effectiveReplicationSpecs','EFFECTIVE')]:
        specs=detail.get(field)
        if specs:
            spec,=specs
            region,=spec['regionConfigs']
            size=region['electableSpecs']['instanceSize']
            if size in ('M10','M20'):
                labels.append(label+'_'+size)
    return ' '.join(labels)


def cluster_events(data,cluster):
    """Solo horas y tipos del despliegue actual. Excluye identidades y contenido de eventos."""
    rows=[]
    for event in data['results']:
        kind=event.get('eventTypeName','')
        stamp=event.get('created','')
        if (event.get('clusterName')==CLUSTER and stamp>=cluster['createDate']
                and re.fullmatch(r'[0-9T:.Z+-]+',stamp)
                and re.fullmatch(r'(?:CLUSTER|MONGOT|SEARCH|HOST|REPLICA_SET|PROCESS)_[A-Z_0-9]+',kind)):
            rows.append(dict(utc=stamp,event=kind))
    return rows


def series(data, prefix=''):
    """Solo nombres de indicadores, unidades, valores y horas UTC. Sin identificadores del servidor."""
    rows = []
    for metric in data['measurements']:
        key = metric['name']
        if not re.fullmatch(r'[A-Z_0-9]+',key) or not any(s in key for s in
                ('CPU','TICKETS','QUEUE','CONNECTIONS','EMBED','LATENCY','THROTTLE',
                 'MEMORY','DISK','IOPS','FTS_QUERY','FTS_INDEX','SWAP','PAGE_FAULT')):
            continue
        points = [[p['timestamp'],round(p['value'],5)] for p in metric['dataPoints']
                  if isinstance(p.get('value'),(int,float)) and p.get('timestamp')]
        if points:
            rows.append(dict(name=prefix+key,units=metric.get('units'),points=points))
    return rows


def terraform(*args, env):
    return subprocess.run(["terraform.exe", *args], cwd=HERE, env=env,
                          stdin=subprocess.DEVNULL, capture_output=True)


def local_resources():
    """Validar también los recursos auxiliares. Nunca volcar el estado a la consola."""
    path = HERE/'terraform.tfstate'
    if not path.exists():
        return {}
    result = {}
    for r in json.loads(path.read_text(encoding='utf-8-sig'))['resources']:
        if r['mode']=='data':
            continue
        address = r['type']+'.'+r['name']
        require(not r.get('module') and address in RESOURCES and address not in result
                and len(r['instances'])==1, 'UNKNOWN_RESOURCE')
        attrs = r['instances'][0]['attributes']
        require(attrs.get('project_id')==PROJECT_ID, 'WRONG_PROJECT')
        if r['type']=='mongodbatlas_database_user':
            username = 'wellmart_app' if r['name']=='app' else 'ola10_setup'
            require(attrs.get('username')==username and len(attrs.get('scopes',[]))==1
                    and attrs['scopes'][0].get('name')==CLUSTER
                    and attrs['scopes'][0].get('type')=='CLUSTER', 'WRONG_USER')
        if r['type']=='mongodbatlas_custom_db_role':
            require(attrs.get('role_name')=='ola10_copiloto', 'WRONG_ROLE')
        if r['type']=='mongodbatlas_project_ip_access_list':
            require(attrs.get('comment')=='Wellmart ROC 10B', 'WRONG_ACCESS')
        result[address]=attrs
    return result


def read_binding():
    if not BINDING.exists():
        return None
    data=json.loads(BINDING.read_text(encoding='ascii'))
    require(data.get('project_id')==PROJECT_ID and data.get('name')==CLUSTER
            and re.fullmatch('ola10-[0-9]{20}',data.get('ensayo',''))
            and (data.get('cluster_id') is None or re.fullmatch('[0-9a-f]{24}',data['cluster_id'])),
            'INVALID_BINDING')
    require('nivel' not in data or (data['nivel']=='M20' and data.get('cluster_id')), 'INVALID_TIER')
    require(data.get("nivel_inicial","M10") in ("M10","M20"),'INVALID_INITIAL_TIER')
    return data


def save_binding(data):
    # Solo metadatos públicos. Se conservan si se interrumpe Terraform.
    temp=BINDING.with_suffix('.json.tmp')
    temp.write_text(json.dumps(data),encoding='ascii')
    temp.replace(BINDING)


def check_stored(binding, stored):
    require(stored.get('project_id')==PROJECT_ID and stored.get('name')==CLUSTER
            and (stored.get('tags') or {}).get(TAG)==binding['ensayo']
            and re.fullmatch('[0-9a-f]{24}',stored.get('cluster_id') or '')
            and binding.get('cluster_id') in (None,stored['cluster_id']), 'WRONG_CLUSTER')


def check_remote(binding, remote):
    tags = remote.get('tags') or []
    labels = [t.get('value') for t in tags if t.get('key')==TAG]
    require(remote.get('name')==CLUSTER and remote.get('groupId')==PROJECT_ID
            and re.fullmatch('[0-9a-f]{24}',remote.get('id') or '')
            and binding.get('cluster_id') in (None,remote['id'])
            and labels==[binding['ensayo']], 'WRONG_REMOTE')


def deployment(action,remote,env):
    resources=local_resources()
    binding=read_binding()
    if binding is None:
        require(not remote and not resources and action!='destroy','UNBOUND_TARGET')
        return dict(project_id=PROJECT_ID,name=CLUSTER,cluster_id=None,nivel_inicial="M20",
                    ensayo=datetime.now(UTC).strftime('ola10-%Y%m%d%H%M%S%f'))
    stored=resources.get(ADDRESS)
    if stored:
        check_stored(binding,stored)
    if not remote:
        if action == 'destroy':
            # Sin clúster no se importa nada. Solo se admite estado auxiliar ya
            # comprobado por local_resources, con el vínculo del mismo ensayo.
            require(resources and not stored, 'MISSING_CLUSTER')
            verify_residual(binding, resources)
            return binding
        require(not stored and not binding.get('cluster_id') and action!='destroy','MISSING_CLUSTER')
        return binding
    check_remote(binding,remote)
    if not stored:
        # Solo una creación propia interrumpida puede recuperarse. El plan es de lectura.
        require(action in ('apply','destroy') and not binding.get('cluster_id'),'IMPORT_REQUIRED')
        imported=terraform('import','-input=false',ADDRESS,PROJECT_ID+'/'+CLUSTER,
                           env=dict(env,TF_VAR_ensayo=binding['ensayo']))
        require(imported.returncode==0,'IMPORT_FAILED')
        stored=local_resources().get(ADDRESS)
        require(stored,'NO_STATE')
        check_stored(binding,stored)
    require(stored['cluster_id']==remote['id'],'WRONG_CLUSTER')
    if not binding.get('cluster_id') and action!='plan':
        binding['cluster_id']=stored['cluster_id']
        save_binding(binding)
    if action!='destroy':
        require(remote['stateName']=='IDLE','WAIT_CLUSTER_'+remote['stateName'])
    return binding


def tier(stored):
    spec, = stored['replication_specs']
    region, = spec['region_configs']
    electable = region['electable_specs']
    require(region['provider_name']=='GCP' and region['region_name']=='CENTRAL_US'
            and electable['node_count']==3 and region['auto_scaling']['disk_gb_enabled']
            and not region['auto_scaling']['compute_enabled'], 'WRONG_TOPOLOGY')
    return electable['instance_size']


def request_m20(cluster_id):
    binding=read_binding()
    require(binding and cluster_id and binding.get('cluster_id')==cluster_id,'WRONG_CLUSTER')
    resources=local_resources()
    require(set(resources)==RESOURCES,'INCOMPLETE_STATE')
    check_stored(binding,resources[ADDRESS])
    require(tier(resources[ADDRESS])=='M10','WRONG_TIER')
    save_binding(dict(binding,nivel='M20'))


def verify_residual(binding, resources):
    """Las etiquetas del clúster ya no están disponibles. Verificar el estado vinculado."""
    require(binding.get('lineage') and binding['lineage'] == state_lineage(), 'UNBOUND_RESIDUAL')
    require(set(resources) <= RESOURCES - {ADDRESS}, 'UNEXPECTED_RESIDUAL')
    if not binding.get('cluster_id'):
        require(not any(k.startswith('mongodbatlas_database_user.') for k in resources),
                'UNBOUND_USERS')
    access = resources.get('mongodbatlas_project_ip_access_list.cliente')
    if access:
        ip = access.get('ip_address') or ''
        require(ip and binding.get('ip_hash') == hashlib.sha256(ip.encode()).hexdigest(), 'WRONG_ACCESS')


def state_lineage():
    path = HERE/'terraform.tfstate'
    if path.exists():
        value = json.loads(path.read_text(encoding='utf-8-sig')).get('lineage')
        require(re.fullmatch('[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}', value or ''), 'INVALID_LINEAGE')
        return value
    return None


def plan_digest(path):
    require(path.is_file() and not path.is_symlink() and path.stat().st_size > 0, 'MISSING_PLAN')
    with path.open('rb') as stream:
        return hashlib.file_digest(stream, 'sha256').digest()


def manage(action):
    # El proveedor recibe la identidad por entorno. Los dos password_wo
    # proceden de variables ephemeral y nunca se serializan en el plan.
    with tempfile.TemporaryDirectory(prefix='ola10-') as folder:
        _manage(action, Path(folder)/'validated.tfplan')


def _manage(action, plan):
    env = {k: v for k, v in os.environ.items() if k.upper() in {
        "PATH", "SYSTEMROOT", "WINDIR", "TEMP", "TMP", "APPDATA", "LOCALAPPDATA",
        "USERPROFILE", "PATHEXT", "SYSTEMDRIVE", "TF_VAR_PROJECT_ID",
        "TF_VAR_CREDENTIAL_EPOCH", "TF_VAR_APP_PASSWORD", "TF_VAR_SETUP_PASSWORD", "TF_VAR_PROTEGER_CLUSTER",
        "MONGODB_ATLAS_CLIENT_ID", "MONGODB_ATLAS_CLIENT_SECRET"}}
    # Windows normaliza os.environ a mayúsculas. Terraform distingue el sufijo.
    for key in list(env):
        if key.startswith("TF_VAR_"):
            env["TF_VAR_" + key[7:].lower()] = env.pop(key)
    require(env.get("TF_VAR_proteger_cluster", "false") in ("true", "false"), "INVALID_PROTECTION")
    ip, remote = identity()
    env.update(TF_VAR_client_ipv4=ip, CHECKPOINT_DISABLE="1", TF_IN_AUTOMATION="1")
    # Si la API falló al confirmar una baja, el reintento solo retira la marca local.
    if action=='destroy' and remote is None and not local_resources():
        previous=read_binding()
        require(previous and previous.get('cluster_id'),'MISSING_CLUSTER')
        BINDING.unlink()
        print("OLA10 DESTROY_OK")
        return
    binding=deployment(action,remote,env)
    env["TF_VAR_ensayo"]=binding["ensayo"]
    # 10F parte del nivel verificado en 10B. Respetar los vínculos anteriores.
    env["TF_VAR_nivel"]=binding.get("nivel_inicial","M10")
    # La vista previa no escribe plan. Para aplicar, solo se admite el artefacto
    # privado de esta invocación, también cuando el plan es de destrucción.
    original = local_resources()
    if binding.get('lineage'):
        require(binding['lineage'] == state_lineage(), 'WRONG_LINEAGE')
    flags = ["-input=false", "-json"]
    removal = action == "destroy"
    if removal:
        require(env.get("TF_VAR_proteger_cluster") != "true"
                and not original.get(ADDRESS, {}).get("termination_protection_enabled")
                and not (remote or {}).get("terminationProtectionEnabled"), "CLUSTER_PROTECTED")
        flags.append("-destroy")
    resize=False
    if binding.get('nivel')=='M20':
        env['TF_VAR_nivel']='M20'
        if not removal:
            resources=local_resources()
            require(set(resources)==RESOURCES,'INCOMPLETE_STATE')
            current=tier(resources[ADDRESS])
            require(current in ('M10','M20'),'WRONG_TIER')
            resize=current=='M10'
            if resize:
                # El mismo plan con la capacidad vigente debe quedar vacío (2 indica cambios).
                baseline=terraform('plan',*flags,'-detailed-exitcode',env=dict(env,TF_VAR_nivel='M10'))
                require(baseline.returncode==0,'BASELINE_NOT_CLEAN')
    if action != "plan":
        flags.append("-out=" + str(plan))
    result = terraform("plan", *flags, env=env)
    require(result.returncode == 0, "PLAN_FAILED")
    fingerprint = plan_digest(plan) if action != 'plan' else None
    counts = None
    changes = {}
    for line in result.stdout.splitlines():
        record = json.loads(line)
        if record.get("type") == "planned_change":
            change = record["change"]
            addr=change["resource"]["addr"]
            require(addr in RESOURCES and addr not in changes, "UNKNOWN_RESOURCE")
            changes[addr]=change["action"]
            if addr==ADDRESS:
                expected='delete' if removal else ('update' if resize else 'create')
                require(change['action']==expected and (removal or resize or not remote),
                        "UNEXPECTED_CLUSTER_CHANGE")
            require(change["action"] in ({"delete"} if removal else {"create","update"}),
                    "UNEXPECTED_CHANGE")
        if record.get("type") == "change_summary":
            counts = record["changes"]
    require(counts is not None, "NO_SUMMARY")
    require(all(counts[key]==list(changes.values()).count(kind)
                for key,kind in [('add','create'),('change','update'),('remove','delete')]),
            'INCONSISTENT_PLAN')
    if resize:
        require(changes=={ADDRESS:'update'},'UNEXPECTED_RESIZE')
    rotation = os.environ.get("OLA10_REPETICION") == "1" and not removal
    if rotation:
        usuarios = {"mongodbatlas_database_user.app", "mongodbatlas_database_user.preparacion"}
        require(remote and binding.get("cluster_id") and set(changes) <= usuarios
                and all(c == "update" for c in changes.values()), "ONLY_ROTATE_USERS")
    if action == "plan":
        print("OLA10 PLAN ADD=%d UPDATE=%d DELETE=%d" %
              (counts["add"], counts["change"], counts["remove"]) +
              (" M10_TO_M20" if resize else "") +
              (" "+remote['stateName']+" "+remote.get('diagnosis','')[:130] if remote else ''))
        return
    if removal:
        require(changes and set(changes) == set(original) and not counts['add'] and not counts['change'],
                "WRONG_TARGET")
        _,latest=identity()
        if remote is None:
            require(latest is None, 'CLUSTER_REAPPEARED')
            verify_residual(binding, original)
        else:
            require(latest and binding['cluster_id'] == remote['id'] and changes.get(ADDRESS)=='delete',
                    'WRONG_CLUSTER')
            check_remote(binding,latest)
            require(not latest.get("terminationProtectionEnabled"), "CLUSTER_PROTECTED")
    else:
        require(counts["remove"] == 0, "UNEXPECTED_DELETE")
        if not BINDING.exists():
            require(counts['add']==len(RESOURCES) and not counts['change'],'UNEXPECTED_PLAN')
        access = 'mongodbatlas_project_ip_access_list.cliente'
        if changes.get(access) == 'create':
            require(access not in original, 'UNEXPECTED_ACCESS_REPLACEMENT')
            # Una creación parcial puede reintentarse desde otra IP si la regla nunca existió.
            binding['ip_hash'] = hashlib.sha256(ip.encode()).hexdigest()
            if state_lineage():
                binding['lineage'] = state_lineage()
            save_binding(binding)
    if resize:
        _,latest=identity()
        require(latest and latest['stateName']=='IDLE' and read_binding()==binding,'CHECK_RESIZE')
        check_remote(binding,latest)
    if rotation or (removal and remote is None):
        # Detectar recursos retirados o reasignados sin replanificar la operación.
        # La comprobación de solo lectura no se aplica ni sustituye al plan guardado.
        drift = terraform('plan', '-input=false', '-json', '-refresh-only', '-detailed-exitcode', env=env)
        require(drift.returncode == 0, 'REMOTE_STATE_CHANGED')
    require(read_binding() == binding and local_resources() == original, 'STATE_CHANGED')
    require(plan_digest(plan) == fingerprint, 'CHANGED_PLAN')
    try:
        # Un plan guardado obsoleto debe fallar, nunca volver a planificar.
        applied = terraform("apply", "-input=false", "-json", str(plan), env=env)
    finally:
        # Una creación fallida también puede haber creado el estado y auxiliares.
        if not removal and not binding.get('lineage') and read_binding() == binding:
            lineage = state_lineage()
            if lineage:
                binding['lineage'] = lineage
                save_binding(binding)
    if applied.returncode:
        summary = applied.stdout.lower()
        info = [word for word in ('timeout','deadline','forbidden','unauthorized','conflict','quota',
                                   'invalid','limit','already','permission','waiting') if word.encode() in summary]
        require(False, "APPLY_FAILED_CHECK_STATE " + ' '.join(info).upper())
    remaining=local_resources()
    if removal:
        require(not remaining,'STATE_NOT_EMPTY')
        _,after=identity()
        require(after is None,'CHECK_DELETION')
        BINDING.unlink()
    else:
        require(set(remaining)==RESOURCES,'INCOMPLETE_STATE')
        stored=remaining[ADDRESS]
        check_stored(binding,stored)
        binding['cluster_id']=stored['cluster_id']
        save_binding(binding)
        _,after=identity()
        require(after,'MISSING_CLUSTER')
        check_remote(binding,after)
        if resize:
            require(tier(stored)=='M20' and after['stateName']=='IDLE','VERIFY_M20')
    print("OLA10 " + action.upper() + "_OK")


def destination(env):
    safe = {k: v for k, v in env.items() if not k.upper().startswith(("TF_", "MONGODB_", "MDB_"))}
    result = terraform("output", "-json", "destino", env=safe)
    require(result.returncode == 0, "NO_STATE")
    config = json.loads(result.stdout)
    binding=read_binding()
    require(binding and binding.get('cluster_id') and
            all(binding[key]==config[key] for key in ('project_id','name','cluster_id','ensayo')) and
            config['project_id']==os.environ['TF_VAR_project_id'] and
            re.fullmatch(r"bigcluster-langgraph\.[a-z0-9]+\.mongodb\.net",config['host']),
            'WRONG_TARGET')
    check_stored(binding,local_resources().get(ADDRESS,{}))
    return config


def main():
    action = sys.argv[1]
    if action=='solicitar-m20':
        request_m20(sys.argv[2])
        print('OLA10 M20_REQUESTED')
        return
    if action in ("plan", "apply", "destroy"):
        manage(action)
        return
    require(action in ("prepare", "run", "rf41", "demo"), "INVALID")
    # Ni la lectura de Terraform ni la verificación del corpus reciben la clave del proveedor.
    key = os.environ.pop("OLA10_RF41_KEY", "")
    usd = os.environ.pop("OLA10_RF41_USD", "")
    config = destination(os.environ)
    env = dict({k:v for k,v in os.environ.items() if k in {
        "PATH","JAVA_HOME","SYSTEMROOT","WINDIR","TEMP","TMP","APPDATA","LOCALAPPDATA",
        "USERPROFILE","PATHEXT","SYSTEMDRIVE"}}, OLA10_PROJECT_ID=config["project_id"],
               OLA10_CLUSTER_ID=config["cluster_id"], OLA10_HOST=config["host"])
    repetir = os.environ.get("OLA10_REPETICION") == "1"
    if repetir:
        env["OLA10_REPETICION"] = "1"
    if action == "rf41":
        require(not repetir or usd == "6.73", "WRONG_AMOUNT")
        resources = local_resources()
        require(key.strip() and re.fullmatch(r"[6-9][.][0-9]{2}", usd)
                and 673 <= int(usd.replace(".", "")) <= 900, "RF41_DISABLED")
        require(set(resources) == RESOURCES and tier(resources[ADDRESS]) == "M20", "WRONG_TIER")
        check = subprocess.run([sys.executable, "-B", "prepare.py", "--verificar"], cwd=HERE,
                               env=dict(env, TF_VAR_setup_password=os.environ["TF_VAR_setup_password"]),
                               capture_output=True)
        require(check.returncode == 0, "RF41_CORPUS")
        env.update(TF_VAR_app_password=os.environ["TF_VAR_app_password"],
                   OLA10_RF41_KEY=key, OLA10_RF41_USD=usd)
        command = [sys.executable, "-B", "-m", "langgraph.evaluacion.ventana", "rf41"]
    elif action == "demo":
        resources = local_resources()
        require(key.strip() and usd == ("0.90" if repetir else "1.00"), "DEMO_DISABLED")
        require(set(resources) == RESOURCES and tier(resources[ADDRESS]) == "M20", "WRONG_TIER")
        env.update(TF_VAR_app_password=os.environ["TF_VAR_app_password"],
                   TF_VAR_setup_password=os.environ["TF_VAR_setup_password"],
                   OLA10_RF41_KEY=key, OLA10_RF41_USD=usd)
        command = [sys.executable, "-B", "-m", "langgraph.evaluacion.demostracion"]
    elif action == "prepare":
        env['TF_VAR_setup_password'] = os.environ['TF_VAR_setup_password']
        stage = (HERE.parents[1]/'target/ola10-bloque.txt').read_text(encoding='ascii').strip()
        modes={'inventario':'--inventario','verificar':'--verificar','grafo':'--prepare-empty-atlas'}
        if stage in ('rf33', 'autoembed'):
            require(not repetir and tier(local_resources()[ADDRESS]) == 'M20', 'WRONG_SESSION')
            command = [sys.executable, '-B', 'prepare.py', '--'+stage]
        elif stage == 'reponer10g':
            require(repetir, "WRONG_SESSION")
            command = [sys.executable, "-B", "-m", "langgraph.evaluacion.reponer"]
        elif stage == 'diagnostico10g':
            command = [sys.executable, "-B", "-m", "langgraph.evaluacion.diagnostico"]
        elif stage=='cotejo':
            command = [sys.executable, "-B", "../integracion/cotejo.py"]
        else:
            require(stage in modes,'INVALID_PREPARATION')
            command = [sys.executable, "-B", "prepare.py",modes[stage]]
    else:
        env['TF_VAR_app_password'] = os.environ['TF_VAR_app_password']
        block = (HERE.parents[1]/'target/ola10-bloque.txt').read_text(encoding='ascii').strip()
        if block == 'probar-autoembed':
            require(not repetir and tier(local_resources()[ADDRESS]) == 'M20', 'WRONG_SESSION')
            target = HERE.parents[1] / 'target'
            jars = (target / 'ola10-classpath.txt').read_text(encoding='utf8').strip()
            require(all(Path(j).is_absolute() and Path(j).is_file() for j in jars.split(os.pathsep)),
                    'INVALID_CLASSPATH')
            cp = os.pathsep.join([str(target/'test-classes'), str(target/'classes'), jars])
            command = ['java', '-cp', cp, 'cloud.bigfito.rag.evaluacion.PruebaAutoEmbed']
        elif block in ('aplicacion-e2e', 'clientes-e2e'):
            require(not repetir and tier(local_resources()[ADDRESS]) == 'M20', 'WRONG_SESSION')
            del env['TF_VAR_app_password']
            env['TF_VAR_setup_password'] = os.environ['TF_VAR_setup_password']
            command = [sys.executable, "-I", "-B", str(HERE.parent/'demo_e2e.py')]
            if block == 'clientes-e2e':
                command.append('--clientes')
        elif block in ('aplicacion', 'revision10j'):
            require(not repetir and tier(local_resources()[ADDRESS]) == 'M20', 'WRONG_SESSION')
            env['TF_VAR_setup_password'] = os.environ['TF_VAR_setup_password']
            # El supervisor tiene su propia ventana de entrada y cierre. No se
            # transmiten credenciales de la cuenta de servicio ni del proveedor.
            comando = [sys.executable, '-I', '-B', str(HERE.parent/'demo_local.py')]
            if block == 'revision10j':
                comando.append('--10j')
            child = subprocess.Popen(comando,
                                     cwd=HERE.parents[1], env=env, stdin=subprocess.DEVNULL,
                                     stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL,
                                     creationflags=subprocess.CREATE_NO_WINDOW)
            try:
                child.wait(timeout=2)
            except subprocess.TimeoutExpired:
                print("OLA10 RUN_OK")
                return
            require(False, 'DEMO_LOCAL_FAILED')
        elif block == 'previo10g':
            command = [sys.executable, "-B", "-m", "langgraph.evaluacion.ventana", "arranque"]
        elif block in ('integracion','cortes10f'):
            # El supervisor da de alta y retira un operador efímero. Los hijos reciben entornos filtrados.
            env['TF_VAR_setup_password'] = os.environ['TF_VAR_setup_password']
            command = [sys.executable, "-B", "../integracion/ensayo.py",block]
        else:
            command = [sys.executable, "-B", "../poc/run.py", "--atlas"]
    raiz = action in ("rf41", "demo") or (action == "run" and block == "previo10g")
    raiz = raiz or (action == "prepare" and stage in ("diagnostico10g", "reponer10g"))
    proc = subprocess.run(command, cwd=HERE.parents[1] if raiz else HERE, env=env, capture_output=True)
    if action in ("rf41", "demo") and proc.returncode:
        require(False, action.upper() + "_FAILED")
    if proc.returncode:
        err = proc.stderr.decode('utf-8',errors='ignore')
        locations = re.findall(r'ola10\.\w+[^(\n]*\((\w+\.java):(\d+)\)', err)
        lines = re.findall(r'File "[^"\n]*[\\/](\w+\.py)", line (\d+)',err)
        codes = re.findall(r'(?:error |code[=: ]+)(\d{1,6})',err)
        types = re.findall(r'\b([A-Za-z]+(?:Exception|Error|Failure))\b',err)
        info = ' '.join([*[t for t in types if t[0].isupper()][:3],*codes[:2],*(n+'='+i for n,i in (locations[:4] or lines[:4]))])
        require(False, action.upper() + "_FAILED " + info.upper()[:145])
    require(destination(os.environ)==config, "WRONG_TARGET")
    print("OLA10 " + action.upper() + "_OK")


if __name__ == "__main__":
    try:
        main()
    except HTTPError as exc:
        print("OLA10 ATLAS_HTTP_" + str(exc.code))
        sys.exit(1)
    except Exception:
        print("OLA10 ERROR_RUNNER")
        sys.exit(1)
