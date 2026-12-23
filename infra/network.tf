variable "vpc_cidr" {
  type    = string
  default = "10.0.0.0/16"
}

resource "aws_security_group" "ledger" {
  name = "ledger-sg"
  ingress {
    description = "app port from within VPC only"
    from_port   = 8080
    to_port     = 8080
    protocol    = "tcp"
    cidr_blocks = [var.vpc_cidr]
  }
}

resource "aws_db_instance" "ledger" {
  identifier          = "ledger-db"
  engine              = "postgres"
  instance_class      = "db.t3.medium"
  publicly_accessible = false
  storage_encrypted   = true
  skip_final_snapshot = false
}
