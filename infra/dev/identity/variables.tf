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
