# Nginx proxy + HTTPS (Let's Encrypt)

| Tên miền | Container |
|---|---|
| https://api.quanlydoan.tech | `tlu-gpms-be:8080` |
| https://canbo.quanlydoan.tech | `tlu-gpms-lecturer:80` |
| https://sinhvien.quanlydoan.tech | `tlu-gpms-student:80` |

Một chứng chỉ tên `quanlydoan` chứa cả 3 tên miền, lưu ở `certbot/conf/` (có private key, đã `.gitignore`).

## Chuẩn bị (làm một lần)
1. **DNS** (🌐 trang quản lý tên miền): tạo 3 bản ghi `A` `api`, `canbo`, `sinhvien` trỏ về IP VPS.
   Kiểm tra: `nslookup api.quanlydoan.tech` ra đúng IP VPS.
2. **Firewall** (🌐 Hostinger): mở cổng `80` và `443` (TCP). Cổng `80` bắt buộc để Let's Encrypt xác minh và gia hạn.
3. **Google Cloud Console** → OAuth client:
   - Authorized JavaScript origins: `https://canbo.quanlydoan.tech`, `https://sinhvien.quanlydoan.tech`
   - Authorized redirect URIs: `https://canbo.quanlydoan.tech/authenticate`, `https://sinhvien.quanlydoan.tech/authenticate`
4. **`services/.env` trên VPS** thêm:
   ```
   APP_ALLOWED_ORIGINS=https://canbo.quanlydoan.tech,https://sinhvien.quanlydoan.tech
   OAUTH2_ALLOWED_REDIRECT_URLS=https://canbo.quanlydoan.tech/authenticate,https://sinhvien.quanlydoan.tech/authenticate
   APP_STUDENT_LOGIN_URL=https://sinhvien.quanlydoan.tech/login
   ```

## Lấy chứng chỉ lần đầu (🖥️ VPS)
Nginx chưa chạy được khi chưa có chứng chỉ, nên lần đầu certbot tự mở cổng 80 (chế độ standalone):
```
cd ~/deployment/proxy && mkdir -p certbot/conf certbot/www
```
```
docker run --rm -p 80:80 -v ~/deployment/proxy/certbot/conf:/etc/letsencrypt certbot/certbot certonly --standalone --cert-name quanlydoan -d api.quanlydoan.tech -d canbo.quanlydoan.tech -d sinhvien.quanlydoan.tech --email <email-cua-ban> --agree-tos --no-eff-email
```
Thấy `Successfully received certificate` là xong.

## Chạy (🖥️ VPS)
```
cd ~/deployment/services && docker compose pull && docker compose up -d
```
```
cd ~/deployment/proxy && docker compose up -d
```

## Kiểm tra
- `https://api.quanlydoan.tech` → JSON `{"code":2000,...}`
- `https://canbo.quanlydoan.tech`, `https://sinhvien.quanlydoan.tech` → trang đăng nhập, có ổ khóa
- Gia hạn thử (không đổi chứng chỉ thật): `docker exec certbot certbot renew --webroot -w /var/www/certbot --dry-run`
- Sau khi chạy ổn: xóa rule cổng `8080` trên firewall Hostinger.

## Sửa cấu hình Nginx
Sửa file trong `conf.d/`, copy lên VPS, rồi:
```
docker exec nginx-proxy nginx -t && docker exec nginx-proxy nginx -s reload
```
