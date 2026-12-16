terraform {
  backend "s3" {
    key          = "autenticacao/terraform.tfstate"
    region       = "us-east-1"
    use_lockfile = true
  }
}
