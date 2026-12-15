terraform {
  required_version = ">= 1.11, < 2.0"
  required_providers {
    mongodbatlas = {
      source  = "mongodb/mongodbatlas"
      version = "~> 2.0"
    }
  }
}

# El proveedor lee la identidad del entorno del proceso.
provider "mongodbatlas" {}

variable "proteger_cluster" {
  type        = bool
  default     = false
  description = "Activar la protección contra eliminación para demostraciones persistentes."
}

variable "nivel" {
  type        = string
  description = "Nivel de los tres nodos del ensayo."
  default     = "M10"
  validation {
    condition     = contains(["M10", "M20"], var.nivel)
    error_message = "Solo se admiten M10 y M20."
  }
}

variable "ensayo" {
  type        = string
  description = "Etiqueta pública del despliegue temporal de 10B."
  validation {
    condition     = can(regex("^ola10-[0-9]{20}$", var.ensayo))
    error_message = "Se requiere una etiqueta de ensayo de 10B."
  }
}

variable "project_id" {
  type        = string
  description = "Identificador del proyecto de pruebas creado previamente en Atlas."
  validation {
    condition     = can(regex("^[a-f0-9]{24}$", var.project_id))
    error_message = "Identificador de proyecto inválido."
  }
}

variable "client_ipv4" {
  type        = string
  description = "Única IP de salida del cliente de prueba."
  validation {
    condition     = can(cidrnetmask("${var.client_ipv4}/32")) && var.client_ipv4 != "0.0.0.0"
    error_message = "Se requiere una sola IPv4."
  }
}

data "mongodbatlas_project" "ola10" {
  name = "02-PRJ-SA-LANGGRAPH"
  lifecycle {
    postcondition {
      condition     = self.id == var.project_id
      error_message = "El destino debe ser el proyecto existente 02-PRJ-SA-LANGGRAPH."
    }
  }
}

resource "mongodbatlas_advanced_cluster" "ola10" {
  project_id                     = data.mongodbatlas_project.ola10.id
  name                           = "bigcluster-langgraph"
  cluster_type                   = "REPLICASET"
  mongo_db_major_version         = "8.0"
  backup_enabled                 = false
  termination_protection_enabled = var.proteger_cluster
  tags                           = { wellmart_ensayo = var.ensayo }

  replication_specs = [{
    region_configs = [{
      provider_name = "GCP"
      region_name   = "CENTRAL_US"
      priority      = 7
      electable_specs = {
        instance_size = var.nivel
        node_count    = 3
      }
      auto_scaling = {
        compute_enabled = false
        # Atlas exige autoescalado de almacenamiento en M10 con autoEmbed.
        disk_gb_enabled = true
      }
    }]
  }]
}

resource "mongodbatlas_project_ip_access_list" "cliente" {
  project_id = data.mongodbatlas_project.ola10.id
  ip_address = var.client_ipv4
  comment    = "Wellmart ROC 10B"
}

output "destino" {
  value = {
    project_id = data.mongodbatlas_project.ola10.id
    cluster_id = mongodbatlas_advanced_cluster.ola10.cluster_id
    name       = mongodbatlas_advanced_cluster.ola10.name
    ensayo     = mongodbatlas_advanced_cluster.ola10.tags["wellmart_ensayo"]
    host       = try(trimsuffix(trimprefix(mongodbatlas_advanced_cluster.ola10.connection_strings.standard_srv, "mongodb+srv://"), "/"), "")
  }
}
