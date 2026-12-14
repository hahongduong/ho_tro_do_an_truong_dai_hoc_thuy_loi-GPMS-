# Docker Tutorial: Deploy TLU GPMS BE lên VPS Hostinger

Ghi chú quy trình build image BE, đẩy lên Docker Hub và chạy trên VPS cùng MySQL.
Mọi giá trị nhạy cảm trong file này chỉ là placeholder `<...>`. **Không ghi secret thật vào file này.**

## Khái niệm cơ bản

### 1. Docker giải quyết vấn đề gì?
Vấn đề kinh điển: *"Máy em chạy được mà, sao lên server lại lỗi?"*. Máy dev và server khác nhau về phiên bản Java, MySQL, hệ điều hành và biến môi trường.

Docker **đóng gói ứng dụng cùng toàn bộ môi trường nó cần** (Java 17, file jar, cấu hình) thành một khối. Khối đó chạy giống hệt nhau ở mọi máy có Docker. Nhờ vậy, trên VPS **không cần cài Java hay MySQL** theo cách thủ công, chỉ cần cài Docker.

### 2. Image (bản đóng gói)
Image là **bản đóng gói chỉ đọc** chứa mọi thứ để chạy ứng dụng. Có thể hình dung nó như file cài đặt hoặc khuôn đúc bánh.
- Trong dự án: `letrungduc123/tlu-gpms-be` gồm Alpine Linux, JRE 17 và `app.jar`. `mysql:8.4` là image MySQL do Docker cung cấp sẵn.
- Image không tự chạy. Phải tạo container từ nó.

### 3. Container
Container là **một bản đang chạy của image**, giống chiếc bánh được đúc ra từ khuôn.
- Một image có thể tạo nhiều container.
- Container có thể start, stop, xóa. **Xóa container không làm mất image**: chỉ cần `docker run` lại là có container mới.
- Dữ liệu ghi bên trong container **mất khi xóa container**, trừ khi lưu ra volume (xem mục 9).
- Trong dự án có 2 container: `mysql` và `tlu-gpms-be`.

### 4. Dockerfile
Dockerfile là **công thức để build image**: dùng image gốc nào, copy file gì, chạy lệnh gì, khởi động bằng lệnh nào.
- `Dockerfile` của dự án có 2 stage. Stage 1 dùng image Maven để build ra `app.jar`. Stage 2 lấy image JRE gọn nhẹ, chỉ copy `app.jar` sang. Kết quả là image cuối không chứa Maven hay mã nguồn, nên nhỏ hơn.
- Lệnh `docker buildx build` đọc Dockerfile và tạo ra image.

### 5. Docker Hub (kho chứa image)
Docker Hub là **kho lưu image trên Internet**, tương tự GitHub nhưng chứa image thay vì mã nguồn.
- Máy local `push` image lên, còn VPS `pull` image về. Nhờ vậy, VPS không cần mã nguồn, cũng không cần build.
- Image chính thức như `mysql` cũng được tải về từ Docker Hub.

### 6. Tag
Tag là **nhãn phiên bản của image**, nằm sau dấu `:`. Ví dụ: `letrungduc123/tlu-gpms-be:1.0.0`.
- Cấu trúc: `<tài khoản>/<tên repo>:<tag>`.
- Mỗi lần sửa code thì build với tag mới (`1.0.1`, `1.0.2`…), không ghi đè tag cũ. Nếu bản mới lỗi, có thể chạy lại tag cũ ngay.
- Không ghi tag thì Docker hiểu là `:latest`. Không nên dùng `latest` khi deploy, vì khó biết đang chạy bản nào.

### 7. Port mapping
Container có mạng riêng. Cổng 8080 bên trong container **mặc định không truy cập được từ bên ngoài**.
- `-p 8080:8080` nghĩa là `-p <cổng VPS>:<cổng trong container>`. Request tới `IP-VPS:8080` được chuyển vào cổng 8080 của container BE.
- Container nào không có `-p` thì không ra được Internet trực tiếp, nhưng các container cùng network vẫn gọi được nó.
- Cổng do Docker mở bỏ qua `ufw`. Vì vậy dự án dùng firewall hPanel để chặn từ bên ngoài.

### 8. Network (mạng nội bộ giữa các container)
Network là **mạng LAN ảo** giữa các container.
- Các container trong cùng network (`tlu-gpms-network`) gọi nhau bằng **tên container**. Vì vậy BE kết nối MySQL bằng `jdbc:mysql://mysql:3306/...`, không cần biết IP.
- Lưu lượng này nằm hoàn toàn bên trong VPS, không đi qua firewall hPanel. Đó là lý do có thể chặn cổng 3306 ra Internet mà BE vẫn dùng MySQL bình thường.
- Trong container, `localhost` là **chính container đó**, không phải VPS. Vì vậy `DB_URL` không dùng được `localhost`.

### 9. Volume
Volume là **ổ lưu trữ nằm ngoài container**, do Docker quản lý trên ổ đĩa VPS.
- `-v mysql-data:/var/lib/mysql` gắn volume `mysql-data` vào thư mục dữ liệu của MySQL.
- Xóa hay tạo lại container `mysql` thì dữ liệu vẫn còn trong volume. Container mới chỉ cần gắn lại đúng volume đó.
- Chỉ lệnh `docker volume rm` mới xóa dữ liệu, và xóa **vĩnh viễn**.

### 10. Docker Compose
Docker Compose là cách **ghi toàn bộ cấu hình container vào file `docker-compose.yml`**, thay cho việc gõ lệnh `docker run` dài.
- Mỗi tham số của `docker run` trở thành một dòng trong file:

  | `docker run` | `docker-compose.yml` |
  |---|---|
  | `--name tlu-gpms-be` | `container_name: tlu-gpms-be` |
  | `letrungduc123/tlu-gpms-be:1.0.0` | `image: letrungduc123/tlu-gpms-be:1.0.0` |
  | `-p 8080:8080` | `ports: ["8080:8080"]` |
  | `--env-file prod.env` | `env_file: .env` |
  | `--network tlu-gpms-network` | `networks: [tlu-gpms-network]` |
  | `-v mysql-data:/var/lib/mysql` | `volumes: [mysql-data:/var/lib/mysql]` |
  | `--restart unless-stopped` | `restart: unless-stopped` |

- Ví dụ file cho BE:
  ```yaml
  services:
    tlu-gpms-be:
      image: letrungduc123/tlu-gpms-be:1.0.0
      container_name: tlu-gpms-be
      restart: unless-stopped
      env_file: .env
      ports:
        - "8080:8080"
      networks:
        - tlu-gpms-network

  networks:
    tlu-gpms-network:
      external: true   # dùng network đã tạo sẵn bằng docker network create
  ```
- Lệnh thường dùng (chạy trong thư mục chứa `docker-compose.yml`):

  | Lệnh | Tác dụng |
  |---|---|
  | `docker compose up -d` | Tạo và chạy container theo file. Nếu file hoặc `.env` đổi thì tự tạo lại container |
  | `docker compose pull` | Tải image theo tag ghi trong file |
  | `docker compose ps` | Xem trạng thái container của file này |
  | `docker compose logs -f` | Xem log |
  | `docker compose down` | Dừng và xóa container (không xóa volume có tên) |

- **Lợi ích khi cập nhật phiên bản:** chỉ cần sửa tag `1.0.0` → `1.0.1` trong file, rồi chạy `docker compose pull` và `docker compose up -d`. Không còn phải gõ lại lệnh `docker run` dài, nên không thể quên `--network` hay `--restart`.
- **Compose không thay phần build và push ở máy local.** Vẫn phải chạy `docker buildx build` và `docker image push` như cũ. Muốn tự động cả phần này thì cần CI/CD (ví dụ GitHub Actions).
- Tutorial chia 2 thư mục: `deployment/infra/` chứa MySQL (ít thay đổi) và `deployment/services/` chứa BE (cập nhật thường xuyên). Nhờ vậy, khi update BE thì không đụng tới MySQL.

### Bức tranh toàn cảnh

```
💻 Local                        ☁️ Docker Hub                 🖥️ VPS
Dockerfile + mã nguồn
   │ docker buildx build
   ▼
Image :1.0.0  ── docker push ──►  letrungduc123/      ── docker pull ──►  Image :1.0.0
                                  tlu-gpms-be:1.0.0                        │ docker run
                                                                           ▼
                                        Internet ──:8080 (port mapping)──► [container tlu-gpms-be]
                                                                           │ tlu-gpms-network
                                                                           ▼  (gọi bằng tên "mysql")
                                                                         [container mysql] ── volume mysql-data
```

## Vị trí thực thi

| Ký hiệu | Nơi chạy |
|---|---|
| 💻 **Local** | PowerShell trên máy cá nhân, trong thư mục `D:\graduation\BE\tlu_gpms_system` |
| 🖥️ **VPS** | Terminal Termius (SSH vào VPS Hostinger) |
| 🌐 **Web** | Trình duyệt: Docker Hub, hPanel Hostinger |
| 🐬 **Workbench** | MySQL Workbench trên máy cá nhân |

---

## Giai đoạn 1: Chuẩn bị mã nguồn (💻 Local)

Ba file sau đã có sẵn trong dự án:

- `src/main/resources/application-prod.properties`: cấu hình production. Mọi secret được đọc từ biến môi trường `${...}`.
- `.dockerignore`: không cho `application.properties` (chứa secret thật), `target/`, `.git`… lọt vào image.
- `Dockerfile` (multi-stage):
  - Stage 1 build file jar bằng Maven.
  - Stage 2 chỉ chứa JRE và jar, đặt sẵn `SPRING_PROFILES_ACTIVE=prod`.

## Giai đoạn 2: Build và đẩy image lên Docker Hub

**Bước 1 (💻 Local):** bật Docker Desktop, rồi build image:

```powershell
docker buildx build -t letrungduc123/tlu-gpms-be:1.0.0 .
```

**Bước 2 (💻 Local):** kiểm tra image không chứa secret. Kết quả chỉ được có `application-prod.properties`:

```powershell
docker run --rm --entrypoint sh letrungduc123/tlu-gpms-be:1.0.0 -c "unzip -l app.jar | grep application"
```

**Bước 3 (💻 Local):** đăng nhập Docker Hub, rồi push image:

```powershell
docker login
```

```powershell
docker image push letrungduc123/tlu-gpms-be:1.0.0
```

## Giai đoạn 3: Dựng MySQL trên VPS (🖥️ VPS)

**Bước 4:** tạo mạng chung cho các container. BE gọi MySQL bằng tên container `mysql`:

```bash
docker network create tlu-gpms-network
```

**Bước 5:** sinh mật khẩu mạnh. Chỉ lưu mật khẩu ở chỗ an toàn, không dán vào chat hay commit:

```bash
openssl rand -base64 24
```

**Bước 6:** chạy MySQL, có volume để giữ dữ liệu và tạo sẵn database:

```bash
docker run --network tlu-gpms-network --name mysql -p 3306:3306 -e MYSQL_ROOT_PASSWORD='<MAT_KHAU_MYSQL>' -e MYSQL_DATABASE=tlu_gpms_system_production -v mysql-data:/var/lib/mysql --restart unless-stopped -d mysql:8.4
```

Mật khẩu root chỉ có tác dụng ở lần khởi tạo đầu tiên, khi volume `mysql-data` còn trống.

`--restart unless-stopped`: khi VPS khởi động lại, Docker tự chạy lại container. Chỉ khi chủ động `docker stop` thì container mới đứng yên.

**Bước 7:** kiểm tra MySQL đã chạy:

```bash
docker ps
```

```bash
docker logs mysql 2>&1 | grep "ready for connections"
```

**Bước 8 (🐬 Workbench):** kết nối thử tới `<IP-VPS>:3306`, user `root`. Ở Giai đoạn 5 sẽ chuyển sang kết nối qua SSH.

## Giai đoạn 4: Chạy BE trên VPS (🖥️ VPS)

**Bước 9:** tạo file biến môi trường:

```bash
nano prod.env
```

Ghi theo dạng `TEN=giatri`, mỗi biến một dòng, không có dấu nháy, không có dấu cách quanh dấu `=`:

```
DB_URL=jdbc:mysql://mysql:3306/tlu_gpms_system_production
DB_USERNAME=root
DB_PASSWORD=<MAT_KHAU_MYSQL>
JWT_SIGN_KEY=<...>
GOOGLE_CLIENT_ID=<...>
GOOGLE_CLIENT_SECRET=<...>
OAUTH2_ALLOWED_REDIRECT_URLS=<...>
CLOUDINARY_CLOUD_NAME=<...>
CLOUDINARY_API_KEY=<...>
CLOUDINARY_API_SECRET=<...>
MAIL_USERNAME=<...>
MAIL_PASSWORD=<...>
SENDGRID_API_KEY=<...>
SENDGRID_FROM=<...>
docker image push letrungduc123/tlu-gpms-be:1.0.2APP_STUDENT_LOGIN_URL=<...>
AI_API_KEY=<...>
```

Thao tác trong `nano`:
- Dán: chuột phải → Paste, hoặc `Ctrl+Shift+V`.
- Lưu: `Ctrl+O`, rồi Enter.
- Thoát: `Ctrl+X`.

Các biến tùy chọn đã có giá trị mặc định: `JWT_TIME_EXPIRATION`, `JWT_TIME_REFRESH`, `MAIL_HOST`, `MAIL_PORT`, `MAIL_ENABLED`, `AI_BASE_URL`, `AI_MODEL`, `MAX_FILE_SIZE`.

**Bước 10:** khóa quyền đọc file:

```bash
chmod 600 prod.env
```

Kiểm tra đủ tên biến. Lệnh này chỉ in tên biến, không in giá trị:

```bash
cut -d= -f1 prod.env
```

**Bước 11:** pull và chạy BE. Lệnh `docker login` chỉ cần khi repo là Private:

```bash
docker login
```

```bash
docker run --name tlu-gpms-be --network tlu-gpms-network -p 8080:8080 --env-file prod.env --restart unless-stopped -d letrungduc123/tlu-gpms-be:1.0.0
```

**Bước 12:** xem log, chờ dòng `Started TluGpmsSystemApplication`. Bấm `Ctrl+C` để thoát xem log, container vẫn chạy:

```bash
docker logs -f tlu-gpms-be
```

Lỗi thường gặp:

| Lỗi trong log | Nguyên nhân |
|---|---|
| `Could not resolve placeholder 'XXX'` | `prod.env` thiếu biến `XXX` |
| `Unknown database` | Database chưa được tạo |
| `Access denied for user 'root'` | `DB_PASSWORD` không khớp mật khẩu MySQL |
| `Communications link failure` | Container `mysql` không chạy, hoặc không cùng network |

**Bước 13 (🌐 Web):** mở `http://<IP-VPS>:8080`. Nếu thấy:

```json
{"code":2000,"message":"Phiên đăng nhập của bạn đã hết hạn"}
```

thì BE đã chạy. Đây là phản hồi bình thường khi request chưa có token.

## Giai đoạn 5: Bảo mật

**Bước 14 (🌐 hPanel → Security → Firewall):** tạo cấu hình firewall rồi **Activate** cho VPS, với các rule:

| Action | Protocol | Port | Source | Ghi chú |
|---|---|---|---|---|
| Accept | SSH (TCP) | 22 | Any / IP cá nhân | **Bắt buộc**, nếu không sẽ mất quyền vào Termius |
| Accept | TCP | 8080 | Any | API của BE |

Mọi cổng khác bị chặn. Sau này, khi deploy FE và HTTPS, thêm `80` và `443`.

Firewall của hPanel chặn ngay từ phía Hostinger, nên chặn được cả các cổng do Docker mở. `ufw` trên VPS không chặn được các cổng này.

**Bước 15 (🐬 Workbench):** tạo kết nối mới với **Connection Method = Standard TCP/IP over SSH**:

| Mục | Giá trị |
|---|---|
| SSH Hostname | `<IP-VPS>:22` |
| SSH Username | `root` |
| SSH Password | mật khẩu **VPS** (Store in Vault…) |
| MySQL Hostname | `127.0.0.1` |
| MySQL Server Port | `3306` |
| Username | `root` |
| Password | mật khẩu **MySQL** (Store in Vault…) |
| Default Schema | `tlu_gpms_system_production` |

**Bước 16 (🌐 hPanel):** khi kết nối SSH ở bước 15 đã chạy được, **xóa rule 3306** (nếu đã mở).

- Từ đây MySQL không còn ra Internet.
- BE vẫn gọi MySQL qua mạng Docker nội bộ `tlu-gpms-network`.

---

## Quy trình cập nhật phiên bản mới

**💻 Local:** tăng tag, không ghi đè tag cũ:

```powershell
docker buildx build -t letrungduc123/tlu-gpms-be:1.0.1 .
```

```powershell
docker image push letrungduc123/tlu-gpms-be:1.0.1
```

**🖥️ VPS:** thay container cũ. Dữ liệu MySQL không bị ảnh hưởng:

```bash
docker pull letrungduc123/tlu-gpms-be:1.0.1
```

```bash
docker rm -f tlu-gpms-be
```

```bash
docker run --name tlu-gpms-be --network tlu-gpms-network -p 8080:8080 --env-file prod.env --restart unless-stopped -d letrungduc123/tlu-gpms-be:1.0.1
```

Khi sửa `prod.env` cũng làm tương tự: `docker rm -f tlu-gpms-be` rồi `docker run` lại. Container không tự đọc lại file env.

> ⚠️ Chế độ `--restart` gắn với từng container. Sau `docker rm -f`, container mới phải có lại `--restart unless-stopped` trong lệnh `docker run`. Nếu thiếu, lần sau VPS khởi động lại thì BE sẽ không tự chạy.

## Lệnh hay dùng trên VPS

| Lệnh | Tác dụng |
|---|---|
| `docker ps` | Liệt kê container đang chạy |
| `docker ps -a` | Liệt kê cả container đã dừng |
| `docker logs -f tlu-gpms-be` | Xem log BE trực tiếp |
| `docker restart tlu-gpms-be` | Khởi động lại BE |
| `docker update --restart unless-stopped mysql tlu-gpms-be` | Bật tự khởi động lại cho container đã tạo mà thiếu `--restart` |
| `docker exec -it mysql mysql -uroot -p` | Vào MySQL bằng dòng lệnh |
| `docker volume ls` | Liệt kê volume (có `mysql-data`) |

> ⚠️ **Không chạy `docker volume rm mysql-data`** khi đã có dữ liệu thật. Lệnh này xóa vĩnh viễn toàn bộ database.

---

## Việc còn lại để khách dùng thử được

- [ ] Sửa CORS và WebSocket đang hardcode `localhost:5173/5174` (`SecurityConfiguration`, `WebSocketConfig`), rồi build image `1.0.1`.
- [ ] Build và deploy FE (Lecturer, Student) với `VITE_API_BASE_URL` trỏ tới BE.
- [ ] Có tên miền và HTTPS (Nginx + Let's Encrypt) để đăng nhập Google. Google không chấp nhận redirect URI dạng IP.
  - Cập nhật redirect URI trong Google Cloud Console.
  - Cập nhật `OAUTH2_ALLOWED_REDIRECT_URLS` và `APP_STUDENT_LOGIN_URL` trong `prod.env`.
- [ ] Khi đã có HTTPS: chuyển cookie sang `secure(true)`.
