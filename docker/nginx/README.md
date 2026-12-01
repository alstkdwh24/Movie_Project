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

## 이미 다른 프로젝트의 proxy가 80·443을 쓰는 서버

이 compose의 nginx·certbot은 쓰지 않고 기존 proxy에 붙입니다. 순서는 [docker/shared-proxy/README.md](../shared-proxy/README.md)에 있습니다.

## 포트원 웹훅

HTTPS가 열린 뒤 포트원 콘솔에 `https://도메인/payment/webhook`을 등록합니다.
