# Las dos contraseñas solo entran por variables efímeras del proceso lanzador.
variable "app_password" {
  type      = string
  sensitive = true
  ephemeral = true
}
variable "setup_password" {
  type      = string
  sensitive = true
  ephemeral = true
}
variable "credential_epoch" {
  type    = number
  default = 1
}

resource "mongodbatlas_custom_db_role" "app" {
  project_id = data.mongodbatlas_project.ola10.id
  role_name  = "ola10_copiloto"
  dynamic "actions" {
    for_each = {
      FIND   = ["faq", "policy", "USUARIO", "session", "session_event", "customer_memory", "agent_execution"]
      INSERT = ["session", "session_event", "customer_memory", "agent_execution"]
      UPDATE = ["session", "session_event", "customer_memory", "agent_execution"]
      REMOVE = ["session", "session_event", "customer_memory"]
    }
    content {
      action = actions.key
      dynamic "resources" {
        for_each = toset(actions.value)
        content {
          database_name   = "wellmart"
          collection_name = resources.value
        }
      }
    }
  }
}

resource "mongodbatlas_database_user" "app" {
  project_id          = data.mongodbatlas_project.ola10.id
  username            = "wellmart_app"
  auth_database_name  = "admin"
  password_wo         = var.app_password
  password_wo_version = var.credential_epoch
  roles {
    role_name     = mongodbatlas_custom_db_role.app.role_name
    database_name = "admin"
  }
  scopes {
    name = mongodbatlas_advanced_cluster.ola10.name
    type = "CLUSTER"
  }
}

resource "mongodbatlas_database_user" "preparacion" {
  project_id          = data.mongodbatlas_project.ola10.id
  username            = "ola10_setup"
  auth_database_name  = "admin"
  password_wo         = var.setup_password
  password_wo_version = var.credential_epoch
  roles {
    role_name     = "dbAdmin"
    database_name = "wellmart"
  }
  roles {
    role_name     = "readWrite"
    database_name = "wellmart"
  }
  scopes {
    name = mongodbatlas_advanced_cluster.ola10.name
    type = "CLUSTER"
  }
}
