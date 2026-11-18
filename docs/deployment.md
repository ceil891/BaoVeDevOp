# 🚀 HƯỚNG DẪN TRIỂN KHAI MÁY CHỦ UBUNTU 24.04 (PRODUCTION DEPLOYMENT)

Tài liệu chi tiết hướng dẫn thiết lập VPS Ubuntu 24.04 theo chuẩn Session 10 & 11: người dùng quản trị riêng, SSH Key-only, bảo mật tường lửa UFW, Docker engine, Nginx reverse proxy với chứng chỉ SSL Let's Encrypt.

---

## 1. Khởi tạo Người dùng Quản trị & Khoá SSH (Session 10)

Đăng nhập vào VPS với quyền `root`:
```bash
ssh root@<IP_VPS>
```

Tạo người dùng quản trị mới (ví dụ `minimart_admin`):
```bash
adduser minimart_admin
usermod -aG sudo minimart_admin
```

Thiết lập SSH Key cho `minimart_admin`:
```bash
mkdir -p /home/minimart_admin/.ssh
cat << 'EOF' >> /home/minimart_admin/.ssh/authorized_keys
<DÁN_PUBLIC_KEY_SSH_CỦA_BẠN_VÀO_ĐÂY>
EOF

chmod 700 /home/minimart_admin/.ssh
chmod 600 /home/minimart_admin/.ssh/authorized_keys
chown -R minimart_admin:minimart_admin /home/minimart_admin/.ssh
```

Tắt đăng nhập bằng mật khẩu và tắt quyền SSH của root:
```bash
sudo sed -i 's/#PasswordAuthentication yes/PasswordAuthentication no/' /etc/ssh/sshd_config
sudo sed -i 's/PasswordAuthentication yes/PasswordAuthentication no/' /etc/ssh/sshd_config
sudo sed -i 's/#PermitRootLogin prohibit-password/PermitRootLogin no/' /etc/ssh/sshd_config
sudo systemctl restart ssh
```

---

## 2. Thiết lập Tường lửa UFW (Port Hardening)

Chỉ mở duy nhất 3 cổng: **22 (SSH)**, **80 (HTTP)**, và **443 (HTTPS)**:
```bash
sudo ufw default deny incoming
sudo ufw default allow outgoing
sudo ufw allow 22/tcp
sudo ufw allow 80/tcp
sudo ufw allow 443/tcp
sudo ufw enable
```

*Kiểm tra:* Toàn bộ các cổng database 5432, cổng service 8080-8084, cổng Prometheus 9090, Grafana 3000, Kibana 5601 sẽ hoàn toàn bị chặn đối với Internet bên ngoài.

---

## 3. Cài đặt Docker & Docker Compose Plugin

```bash
sudo apt update && sudo apt install -y ca-certificates curl gnupg
sudo install -m 0755 -d /etc/apt/keyrings
curl -fsSL https://download.docker.com/linux/ubuntu/gpg | sudo gpg --dearmor -o /etc/apt/keyrings/docker.gpg
sudo chmod a+r /etc/apt/keyrings/docker.gpg

echo \
  "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.gpg] https://download.docker.com/linux/ubuntu \
  $(. /etc/os-release && echo "$VERSION_CODENAME") stable" | \
  sudo tee /etc/apt/sources.list.d/docker.list > /dev/null

sudo apt update
sudo apt install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin

# Cấp quyền cho minimart_admin chạy docker không cần sudo
sudo usermod -aG docker minimart_admin
newgrp docker
```

---

## 4. Cài đặt Chứng chỉ SSL Let's Encrypt (Session 11)

Cài đặt Certbot và lấy chứng chỉ cho tên miền thật của nhóm:
```bash
sudo apt install -y certbot
sudo certbot certonly --standalone -d minimart.your-domain.edu.vn
```

Chứng chỉ sẽ được lưu tại:  
`/etc/letsencrypt/live/minimart.your-domain.edu.vn/fullchain.pem`  
`/etc/letsencrypt/live/minimart.your-domain.edu.vn/privkey.pem`

---

## 5. Triển khai Hệ thống MiniMart từ Image ghcr.io

Đăng nhập vào GitHub Container Registry:
```bash
echo "<GITHUB_PERSONAL_ACCESS_TOKEN>" | docker login ghcr.io -u <GITHUB_USERNAME> --password-stdin
```

Sao chép thư mục `deploy/` lên VPS và chạy:
```bash
cd /opt/minimart/deploy
cp .env.example .env
nano .env # Cập nhật mật khẩu thật và GITHUB_REPO

# Kéo image và khởi động
docker compose -f docker-compose.prod.yml pull
docker compose -f docker-compose.prod.yml up -d
```

Kiểm tra:
```bash
docker compose -f docker-compose.prod.yml ps
```
Toàn bộ container sẽ chạy ở trạng thái `Up (healthy)`!
