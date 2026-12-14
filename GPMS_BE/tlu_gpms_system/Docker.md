# Identity service
This microservice is responsible for:
* Onboarding users
* Roles and permissions
* Authentication

## Tech stack
* Build tool: maven >= 3.9.5
* Java: 25
* Framework: Spring boot 4.1.0
* DBMS: MySQL

## Prerequisites
* Java SDK 25
* A MySQL server

## Start application
`mvn spring-boot:run`

## Build application
`mvn clean package`

## Docker guideline
### Build docker image
`docker buildx build -t letrungduc123/tlu-gpms-be:1.0.0 .`

### Push docker image to Docker Hub
`docker image push letrungduc123/tlu-gpms-be:1.0.0`

### Create network: - Chay trong terminal Terminus 
`docker network create tlu-gpms-network`

### Start MySQL in tlu-gpms-network
`docker run --network tlu-gpms-network --name mysql -p 3306:3306 -e MYSQL_ROOT_PASSWORD=<MAT_KHAU_ROOT_MYSQL> -d mysql:8.4.13.1-oraclelinux9`

### Tạo và chạy container BE trên VPS
- Tạo file 
Lệnh 1: cd ~
Lệnh 2: nano prod.env
=> Dán nội dung File cấu hình 
Dán xong chạy lệnh Ctrx X => Enter để lưu file. Ctr + O để thoát 
- Kiểm tra DB đã có chưa
  docker exec -it mysql mysql -uroot -p -e "SHOW DATABASES;"
- Login
  docker login
- Chạy BE 
docker run --name tlu-gpms-be --network tlu-gpms-network -p 8080:8080 --env-file prod.env -d letrungduc123/tlu-gpms-be:1.0.0
- Khởi động BE
  docker logs -f tlu-gpms-be


## Install Docker on ubuntu

# Add Docker's official GPG key:
sudo apt-get update
sudo apt-get install ca-certificates curl
sudo install -m 0755 -d /etc/apt/keyrings
sudo curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
sudo chmod a+r /etc/apt/keyrings/docker.asc

# Add the repository to Apt sources:
echo \
"deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu \
$(. /etc/os-release && echo "$VERSION_CODENAME") stable" | sudo tee /etc/apt/sources.list.d/docker.list > /dev/null

sudo apt-get update

sudo apt-get install docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin

sudo docker run hello-world