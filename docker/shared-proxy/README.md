# ai-office-server proxy를 같이 쓰는 서버에 올리기 (movie.agentcloudllm.me)

80·443은 이미 `ai-office-server`의 proxy(nginx 컨테이너)가 쓰고 있습니다. 영화관은 **ai-office 저장소 파일을 고치지 않고**, 덮어쓰기 파일만 더해 그 proxy에 붙입니다.

```
인터넷 ─ 80·443 ─ ai-office proxy ─┬─ edge 네트워크 ─ ai-office app   (그대로)
                                     └─ movie-edge 네트워크 ─ movie-app (영화관 앱만)
```
- 영화관 앱은 `movie-edge`에만 붙어서 ai-office의 app·DB 네트워크(edge·backend)에 닿지 않습니다.
- proxy 설정은 `resolver` + 변수로 영화관 앱을 찾습니다. 영화관 앱이 꺼져 있어도 proxy는 정상 시작합니다(영화관 주소만 502).

| 파일 | 쓰는 곳 |
|---|---|
| `movie.override.yml` | Movie_Project: 앱을 `movie-edge` 네트워크에 붙인다 |
| `ai-office-proxy.override.yml` | ai-office-server: proxy에 `movie-edge`와 영화관 nginx 설정을 더한다 |
| `movie-http.conf` / `movie-https.conf` | 인증서 받기 전 / 받은 뒤 nginx 설정 |

## 순서 (서버 홈 폴더에 `ai-office-server`와 `Movie_Project`가 나란히 있다고 가정)

### 0. DNS
도메인 DNS에 A 레코드 `movie` → `129.154.200.67`을 추가합니다.

### 1. 영화관 띄우기
```bash
cd ~ && git clone https://github.com/alstkdwh24/Movie_Project.git && cd Movie_Project
```
`.env`를 만들고(README "Docker로 실행"의 변수) 아래 두 줄을 더합니다.
```
COMPOSE_FILE=docker-compose.yml:docker/shared-proxy/movie.override.yml
APP_PORT=18080
```
```bash
docker network create movie-edge              # 처음 한 번만. 두 compose 어느 쪽도 소유하지 않게 따로 만든다
docker compose pull app                       # CI가 Docker Hub에 올린 arm64 이미지(alstkdwh24/movie-app)를 받는다. 서버에서 빌드하지 않는다
docker compose up -d --no-build db app
curl -I http://127.0.0.1:18080/auth/login     # 200이면 정상
```
새 버전 배포: master에 머지되면 CI가 이미지를 올리므로 서버에서 `docker compose pull app && docker compose up -d --no-build app`.
되돌리기: `.env`에 `APP_TAG=<이전 커밋 SHA>`를 넣고 같은 명령을 실행합니다.

### 2. ai-office proxy에 붙이기 (HTTP)
`~/ai-office-server/.env`의 `COMPOSE_FILE` 끝에 덮어쓰기를 이어 붙이고 모드를 정합니다.
```
COMPOSE_FILE=docker-compose.yml:docker-compose.vm.yml:../Movie_Project/docker/shared-proxy/ai-office-proxy.override.yml
MOVIE_NGINX_MODE=http
```
```bash
cd ~/ai-office-server
docker compose config --quiet && echo OK        # 합친 설정에 오류가 없는지 먼저 확인
docker compose up -d --no-deps proxy            # proxy만 다시 만든다(ai-office가 몇 초 끊김)
curl -sI https://agentcloudllm.me | head -1     # ai-office가 그대로인지
curl -sI http://movie.agentcloudllm.me/auth/login | head -1
```

### 3. 영화관 인증서 받기 (ai-office의 certbot 사용)
```bash
cd ~/ai-office-server
docker compose run --rm --no-deps --entrypoint certbot certbot certonly --webroot -w /var/www/certbot \
  -d movie.agentcloudllm.me --email 이메일 --agree-tos --no-eff-email --non-interactive --dry-run
```
`--dry-run`이 성공하면 `--dry-run`을 빼고 한 번 더 실행해 실제 인증서를 받습니다.

### 4. HTTPS로 바꾸기
`~/ai-office-server/.env`에서 `MOVIE_NGINX_MODE=https`로 바꿉니다.
```bash
docker compose up -d --no-deps proxy
curl -sI https://movie.agentcloudllm.me/auth/login | head -1
curl -sI https://agentcloudllm.me | head -1
```
**인증서를 받기 전에 https로 바꾸면 proxy가 시작하지 못해 ai-office도 멈춥니다.** 반드시 3단계 뒤에 합니다.

### 갱신
ai-office의 certbot 컨테이너가 12시간마다 `certbot renew`로 서버의 모든 인증서를 갱신하고, proxy가 6시간마다 다시 읽습니다. 영화관 인증서도 따로 할 일이 없습니다.

### 영화관 nginx 설정(`movie-*.conf`)을 바꾼 뒤
`git pull` 뒤에 **반드시 `--force-recreate`**로 proxy를 다시 만듭니다.
```bash
cd ~/Movie_Project && git pull
cd ~/ai-office-server && docker compose up -d --no-deps --force-recreate proxy
docker exec ai-office-server-proxy-1 grep -h burst /etc/nginx/conf.d/movie.conf   # 바꾼 값이 보이는지
```
- 파일 내용만 바뀌면 compose 설정은 그대로라 `up -d`가 `Running`으로 넘어가고 컨테이너를 다시 만들지 않습니다.
- 파일 하나만 붙인 마운트는 `git pull`이 파일을 새로 바꿔 끼워도 컨테이너가 예전 파일을 계속 봅니다(2026-12-01에 burst 40→200 반영이 이 때문에 빠졌다).

## 되돌리기
`~/ai-office-server/.env`의 `COMPOSE_FILE`에서 덧붙인 경로를 지우고 `docker compose up -d --no-deps proxy`를 실행하면 원래 proxy로 돌아갑니다. 영화관은 `cd ~/Movie_Project && docker compose down`(볼륨과 `movie-edge` 네트워크는 남습니다).

## 주의
- ai-office의 `nginx/init-letsencrypt.sh`는 다시 실행할 때 `certbot/` 폴더를 지우라고 안내합니다. 그 폴더에는 영화관 인증서도 들어 있으니, 지웠다면 3단계를 다시 합니다.
- ai-office 쪽 COMPOSE_FILE을 바꾼 뒤에는 ai-office를 배포할 때도 이 덮어쓰기가 함께 읽힙니다. **영화관 폴더를 옮기거나 지우거나 `movie-edge` 네트워크를 지우면 ai-office proxy가 다시 시작하지 못하므로**, 그 전에 위 되돌리기를 합니다.
