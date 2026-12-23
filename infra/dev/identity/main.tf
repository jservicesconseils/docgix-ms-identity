terraform {
  required_version = ">= 1.7.0"
  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 5.0"
    }
    archive = {
      source  = "hashicorp/archive"
      version = "~> 2.4"
    }
  }
  # État local pour l'instant. Avant tout usage partagé, ajouter un backend S3
  # comme dans cornalix-ms-identity/infra/bootstrap.
}

provider "aws" {
  region = var.aws_region
}

locals {
  prefix = "${var.project}-${var.environment}"
}

resource "aws_cognito_user_pool" "identity" {
  name           = "${local.prefix}-user-pool"
  user_pool_tier = "ESSENTIALS"

  username_attributes      = ["email"]
  auto_verified_attributes = ["email"]

  username_configuration {
    case_sensitive = false
  }

  # À garder aligné avec docgix-ui/src/app/shared/password-rules.ts
  password_policy {
    minimum_length    = 12
    require_lowercase = true
    require_uppercase = true
    require_numbers   = true
    require_symbols   = true

    # À garder aligné avec member/Invitations.java
    temporary_password_validity_days = 7
  }

  admin_create_user_config {
    # false : l'inscription en ligne reste ouverte.
    allow_admin_create_user_only = false
    invite_message_template {
      email_subject = "Votre invitation à DocGix"
      email_message = "Bonjour,<br><br>Un collègue vous invite à utiliser DocGix.<br><br>Adresse : <a href=\"${var.ui_url}/login\">${var.ui_url}/login</a><br>Courriel : {username}<br>Mot de passe provisoire : <strong>{####}</strong><br><br>Il est valable 7 jours. Vous choisirez le vôtre à la première connexion."
      sms_message   = "DocGix : {username}, mot de passe provisoire {####}"
    }
  }

  # Exigée par docgix-ms-identity pour l'équipe DocGix, et pour les
  # administrateurs des organisations qui l'ont choisi.
  mfa_configuration = "OPTIONAL"
  software_token_mfa_configuration {
    enabled = true
  }

  verification_message_template {
    default_email_option = "CONFIRM_WITH_CODE"
    email_subject        = "Votre code DocGix"
    email_message        = "Bonjour,<br><br>Votre code DocGix est : <strong>{####}</strong><br><br>Si vous n'avez rien demandé, ignorez ce message."
  }

  schema {
    name                = "tenant_id"
    attribute_data_type = "String"
    mutable             = true
    string_attribute_constraints {
      min_length = 1
      max_length = 64
    }
  }

  schema {
    name                = "role"
    attribute_data_type = "String"
    mutable             = true
    string_attribute_constraints {
      min_length = 1
      max_length = 30
    }
  }

  # Formulaire d'inscription en JSON, relu par docgix-ms-identity.
  schema {
    name                = "signup"
    attribute_data_type = "String"
    mutable             = true
    string_attribute_constraints {
      min_length = 0
      max_length = 2048
    }
  }

  lambda_config {
    pre_token_generation_config {
      lambda_arn     = aws_lambda_function.pre_token_generation.arn
      lambda_version = "V2_0"
    }
  }

  # Changer un attribut existant recréerait l'annuaire et perdrait les comptes.
  lifecycle {
    prevent_destroy = true
    ignore_changes  = [schema]
  }
}

resource "aws_cognito_user_pool_client" "ui" {
  name            = "${local.prefix}-ui"
  user_pool_id    = aws_cognito_user_pool.identity.id
  generate_secret = false

  explicit_auth_flows = ["ALLOW_USER_PASSWORD_AUTH", "ALLOW_REFRESH_TOKEN_AUTH"]

  # Ne révèle pas si un courriel a un compte.
  prevent_user_existence_errors = "ENABLED"
  enable_token_revocation       = true

  # IMPORTANT : sans cette liste, n'importe quel utilisateur connecté pourrait
  # changer lui-même custom:tenant_id et custom:role, donc entrer dans une autre
  # organisation. Seul docgix-ms-identity écrit ces deux attributs.
  write_attributes = ["email", "name", "custom:signup"]
  read_attributes  = ["email", "email_verified", "name", "custom:tenant_id", "custom:role"]

  access_token_validity  = 60
  id_token_validity      = 60
  refresh_token_validity = 30
  token_validity_units {
    access_token  = "minutes"
    id_token      = "minutes"
    refresh_token = "days"
  }
}

data "archive_file" "pre_token_generation" {
  type        = "zip"
  source_file = "${path.module}/../../../lambda/pre-token-generation/index.py"
  output_path = "${path.module}/.build/pre-token-generation.zip"
}

resource "aws_iam_role" "pre_token_generation" {
  name = "${local.prefix}-pre-token-generation"
  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Principal = { Service = "lambda.amazonaws.com" }
      Action    = "sts:AssumeRole"
    }]
  })
}

resource "aws_iam_role_policy_attachment" "pre_token_generation_logs" {
  role       = aws_iam_role.pre_token_generation.name
  policy_arn = "arn:aws:iam::aws:policy/service-role/AWSLambdaBasicExecutionRole"
}

resource "aws_lambda_function" "pre_token_generation" {
  function_name    = "${local.prefix}-pre-token-generation"
  role             = aws_iam_role.pre_token_generation.arn
  handler          = "index.handler"
  runtime          = "python3.13"
  timeout          = 5
  filename         = data.archive_file.pre_token_generation.output_path
  source_code_hash = data.archive_file.pre_token_generation.output_base64sha256
}

resource "aws_lambda_permission" "pre_token_generation" {
  statement_id  = "AllowCognitoInvoke"
  action        = "lambda:InvokeFunction"
  function_name = aws_lambda_function.pre_token_generation.function_name
  principal     = "cognito-idp.amazonaws.com"
  source_arn    = aws_cognito_user_pool.identity.arn
}
