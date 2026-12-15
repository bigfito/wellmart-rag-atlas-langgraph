# Comprobar el plan sin acceso remoto y sin generar secretos reales.
mock_provider "mongodbatlas" {
  mock_data "mongodbatlas_project" {
    defaults = {
      id = "000000000000000000000001"
    }
  }
}

variables {
  proteger_cluster = false
  ensayo           = "ola10-20261215070000000000"
  project_id       = "000000000000000000000001"
  client_ipv4      = "192.0.2.10"
  app_password     = sha256("entrada sintética para el proveedor simulado")
  setup_password   = sha256("preparación simulada sin acceso a Atlas")
}

run "solo_destino_temporal" {
  command = plan

  assert {
    condition = (
      mongodbatlas_advanced_cluster.ola10.project_id == var.project_id &&
      mongodbatlas_advanced_cluster.ola10.name == "bigcluster-langgraph" &&
      mongodbatlas_advanced_cluster.ola10.tags["wellmart_ensayo"] == var.ensayo &&
      !mongodbatlas_advanced_cluster.ola10.replication_specs[0].region_configs[0].auto_scaling.compute_enabled &&
      mongodbatlas_advanced_cluster.ola10.replication_specs[0].region_configs[0].electable_specs.node_count == 3 &&
      mongodbatlas_advanced_cluster.ola10.replication_specs[0].region_configs[0].electable_specs.instance_size == "M10" &&
      mongodbatlas_advanced_cluster.ola10.replication_specs[0].region_configs[0].auto_scaling.disk_gb_enabled &&
      mongodbatlas_advanced_cluster.ola10.replication_specs[0].region_configs[0].provider_name == "GCP" &&
      mongodbatlas_advanced_cluster.ola10.replication_specs[0].region_configs[0].region_name == "CENTRAL_US" &&
      !mongodbatlas_advanced_cluster.ola10.termination_protection_enabled
    )
    error_message = "La topología no corresponde al ensayo temporal."
  }

  assert {
    condition = (
      one(mongodbatlas_database_user.app.scopes).name == "bigcluster-langgraph" &&
      one(mongodbatlas_database_user.preparacion.scopes).name == "bigcluster-langgraph" &&
      mongodbatlas_project_ip_access_list.cliente.ip_address == var.client_ipv4
    )
    error_message = "Revisar alcance de usuarios e IP del ensayo."
  }
}

run "ampliar_a_m20" {
  command = plan
  variables {
    nivel            = "M20"
    proteger_cluster = true
  }
  assert {
    condition = (
      mongodbatlas_advanced_cluster.ola10.termination_protection_enabled &&
      mongodbatlas_advanced_cluster.ola10.replication_specs[0].region_configs[0].electable_specs.instance_size == "M20" &&
      mongodbatlas_advanced_cluster.ola10.replication_specs[0].region_configs[0].electable_specs.node_count == 3 &&
      mongodbatlas_advanced_cluster.ola10.replication_specs[0].region_configs[0].auto_scaling.disk_gb_enabled &&
      !mongodbatlas_advanced_cluster.ola10.replication_specs[0].region_configs[0].auto_scaling.compute_enabled
    )
    error_message = "Revisar capacidad de la réplica."
  }
}

run "rechazar_otro_nivel" {
  command = plan
  variables {
    nivel = "M30"
  }
  expect_failures = [var.nivel]
}

run "rechazar_acceso_universal" {
  command = plan
  variables {
    client_ipv4 = "0.0.0.0/0"
  }
  expect_failures = [var.client_ipv4]
}

run "rechazar_etiqueta_ajena" {
  command = plan
  variables {
    ensayo = "otro-ensayo"
  }
  expect_failures = [var.ensayo]
}

run "rechazar_otro_proyecto" {
  command = plan
  override_data {
    target = data.mongodbatlas_project.ola10
    values = {
      id = "000000000000000000000002"
    }
  }
  expect_failures = [data.mongodbatlas_project.ola10]
}
