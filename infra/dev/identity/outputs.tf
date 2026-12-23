output "user_pool_id" {
  value = aws_cognito_user_pool.identity.id
}

output "client_id" {
  value = aws_cognito_user_pool_client.ui.id
}
