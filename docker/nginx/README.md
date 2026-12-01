# OCI 무료 서버 배포 (nginx + Let's Encrypt)

## 0. 서버 준비

- 인스턴스: **Ampere A1(ARM) 2 OCPU · 12GB 정도**를 권합니다. AMD Micro(1GB)는 MySQL과 Spring을 같이 띄우기에 메모리가 모자랍니다. 이미지·JDK·MySQL 모두 ARM(arm64) 이미지가 있어 그대로 빌드됩니다.
- 방화벽은 **두 곳**을 열어야 합니다.
  1. OCI 콘솔: VCN → Security List(또는 NSG)에 TCP 80, 443 Ingress 추가
  2. 서버 안: OCI Ubuntu·Oracle Linux 이미지는 iptables가 22번 말고는 막혀 있습니다.
     ```bash
     sudo iptables -I INPUT 6 -p tcp --dport 80 -j ACCEPT
     sudo iptables -I INPUT 6 -p tcp --dport 443 -j ACCEPT
     sudo netfilter-persistent save   # Ubuntu
     ```
- Docker 설치 후 저장소를 받아 `.env`를 만듭니다(README "Docker로 실행"). 도메인 관련 값을 추가합니다.
  ```
  DOMAIN=도메인
  NGINX_MODE=http
  ```
- 도메인 DNS의 A 레코드를 서버 공인 IP로 지정합니다.

## 1. HTTP로 띄우기

```bash
docker compose up -d --build
```
`http://도메인/`이 열리는지 확인합니다.

## 2. 인증서 받기

```bash
docker compose run --rm certbot certonly --webroot -w /var/www/certbot -d "$DOMAIN" --email 이메일 --agree-tos --no-eff-email
```
(`$DOMAIN`이 셸에 없으면 도메인을 직접 적습니다.)

## 3. HTTPS로 바꾸기

`.env`에서 `NGINX_MODE=https`로 바꾸고 nginx만 다시 만듭니다.
```bash
docker compose up -d nginx
```
`https://도메인/`이 열리고 `http://`는 https로 넘어가는지 확인합니다.

## 4. 인증서 자동 갱신 (90일마다 만료)

서버 crontab(`crontab -e`)에 추가합니다. 저장소 경로는 실제 경로로 바꿉니다.
```
0 4 * * 1 cd /home/ubuntu/Movie_Project && docker compose run --rm certbot renew --quiet && docker compose exec nginx nginx -s reload
```

## 이미 nginx가 도는 서버에 같이 올릴 때 (movie.agentcloudllm.me)

이 경우 compose의 nginx·certbot은 쓰지 않습니다. 기존 nginx가 80·443을 쓰고 있어 같이 띄우면 포트가 충돌합니다.

1. 먼저 서버 상태를 확인합니다.
   ```bash
   free -h                       # 남은 메모리 (MySQL + Spring에 1.5GB 이상 여유 권장)
   ss -ltnp | grep -E ':18080|:3306'   # 쓸 포트가 비어 있는지
   which nginx; docker ps --format '{{.Names}} {{.Image}}' | grep -i nginx   # 기존 nginx가 호스트 설치인지 컨테이너인지
   ```
2. DNS에 A 레코드 `movie` → 서버 IP를 추가합니다.
3. 저장소를 받고 `.env`에 `APP_PORT=18080`을 넣은 뒤 앱과 DB만 띄웁니다.
   ```bash
   docker compose up -d --build db app
   curl -I http://127.0.0.1:18080/auth/login   # 200이면 정상
   ```
4. 기존 nginx에 server 블록을 추가합니다(호스트에 설치된 nginx 기준).
   ```bash
   sudo cp docker/nginx/host/movie.agentcloudllm.me.conf /etc/nginx/sites-available/
   sudo ln -s /etc/nginx/sites-available/movie.agentcloudllm.me.conf /etc/nginx/sites-enabled/
   sudo nginx -t && sudo systemctl reload nginx
   sudo certbot --nginx -d movie.agentcloudllm.me   # 인증서 발급 + 443·리다이렉트 자동 추가
   ```
   기존 nginx가 **컨테이너**라면 `127.0.0.1`이 그 컨테이너 자신을 가리키므로 위 파일을 그대로 쓸 수 없습니다. 그때는 `proxy_pass`를 `http://host.docker.internal:18080`(nginx 컨테이너에 `extra_hosts: ["host.docker.internal:host-gateway"]` 필요)로 바꾸거나, 두 compose를 같은 Docker 네트워크에 묶습니다.
5. `https://movie.agentcloudllm.me/`가 열리는지 확인합니다. certbot을 apt로 설치했다면 갱신 타이머가 이미 있습니다(`systemctl list-timers | grep certbot`).

## 포트원 웹훅

HTTPS가 열린 뒤 포트원 콘솔에 `https://도메인/payment/webhook`을 등록합니다.
