variable "project" {
  type    = string
  default = "docgix"
}

variable "environment" {
  type    = string
  default = "dev"
}

variable "aws_region" {
  description = "Même région que Cornalix, à confirmer pour des clients au Togo."
  type        = string
  default     = "ca-central-1"
}

variable "ui_url" {
  description = "Adresse de docgix-ui, sans barre finale. Écrite dans le courriel d'invitation."
  type        = string
}
