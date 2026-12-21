# Deploying the engine to Heroku (minimum spec)

| Item | Choice | Approx. cost |
|---|---|---|
| Dyno | 1 × **Eco** (512 MB, sleeps after 30 min idle) | $5/month Eco plan (1000 dyno-hours shared by all Eco apps) |
| Database | Keep the existing **Neon** Postgres (free tier) | $0 |
| Build | Heroku Gradle buildpack (`system.properties` pins Java 21, `./gradlew stage` builds the boot jar) | — |
| Deploy | GitHub Actions: tests, then `git push` to Heroku, then a smoke test | — |

> Upgrade path: an Eco dyno sleeps when idle, so the first request after idle waits for Spring Boot to boot
> (roughly 20–40 s). If that hurts, run `heroku ps:type web=basic` ($7/month, never sleeps). Nothing else changes.

## 1. One-time setup (run on your machine)

```sh
heroku login
heroku create <app-name> --stack heroku-24          # e.g. usc-engine
heroku buildpacks:set heroku/gradle -a <app-name>
heroku ps:type web=eco -a <app-name>                 # requires the Eco plan on the account
```

### Config vars
The app has **no secrets in the repo**. Set them as config vars:

```sh
heroku config:set -a <app-name> \
  JDBC_DATABASE_URL='jdbc:postgresql://<neon-host>/<db>?sslmode=require' \
  JDBC_DATABASE_USERNAME='<neon-user>' \
  JDBC_DATABASE_PASSWORD='<neon-password>' \
  JWT_SECRET="$(openssl rand -base64 64 | tr -d '\n')" \
  MAIL_USERNAME='<gmail-address>' \
  MAIL_PASSWORD='<gmail-app-password>' \
  FRONTEND_BASE_URL='https://<frontend-domain>' \
  DB_POOL_SIZE=5
```

| Var | Required | Purpose |
|---|---|---|
| `JDBC_DATABASE_URL` / `_USERNAME` / `_PASSWORD` | yes | Postgres connection (Neon needs `?sslmode=require`) |
| `JWT_SECRET` | yes | Base64 HMAC key for signing JWTs. Changing it logs everyone out. |
| `MAIL_USERNAME` / `MAIL_PASSWORD` | for emails | Gmail SMTP (app password) |
| `FRONTEND_BASE_URL` | yes | Used in the password-reset link sent by email |
| `DB_POOL_SIZE` | no (5) | Hikari pool size |
| `SHOW_SQL` | no (false) | Log SQL statements |
| `PORT` | set by Heroku | HTTP port |

### GitHub Actions
In the GitHub repo settings → *Secrets and variables → Actions*:
* Secret `HEROKU_API_KEY`: create it with `heroku authorizations:create -d "github-actions"`
* Variable `HEROKU_APP_NAME`: `<app-name>`

From then on, every push to `main` runs the tests and deploys. The deploy job is skipped while `HEROKU_APP_NAME` is unset.

### Custom domain (optional)
```sh
heroku domains:add api-dev.urbansolecare.com -a <app-name>
heroku certs:auto:enable -a <app-name>
```
Point the DNS CNAME to the target that `heroku domains` prints. If you keep the domain, the frontend needs no change.
Otherwise set `VITE_BACKEND_API_URL` in the frontend to `https://<app-name>.herokuapp.com`.

## 2. Decommission the old infra (after Heroku is verified)
* Stop the `usc-engine` container on the EC2 host, then stop or terminate the instance and remove the `usc-ec2` self-hosted runner.
* Delete the Docker Hub secrets (`DOCKER_USERNAME`, `DOCKER_PASSWORD`) from the repo.

## 3. Create the first admin (for the backoffice endpoints)
Admins move orders through the statuses and mark COD payments as paid (`/v1/backoffice/orders`). Register the user normally, then run in Neon:

```sql
INSERT INTO engine.roles (name, description, creator_id, updater_id)
VALUES ('ROLE_ADMIN', 'Backoffice administrator', 'SYSTEM', 'SYSTEM')
ON CONFLICT DO NOTHING;

INSERT INTO engine.users_roles (user_id, role_id)
SELECT u.id, r.id FROM engine.users u, engine.roles r
WHERE lower(u.email) = lower('<admin-email>') AND r.name = 'ROLE_ADMIN';
```

## 4. Local development
```sh
docker compose up -d                                   # Postgres on :5432
SPRING_PROFILES_ACTIVE=local ./gradlew bootRun         # uses application-local.properties
```

## Useful commands
```sh
heroku logs --tail -a <app-name>
heroku ps -a <app-name>
heroku releases -a <app-name>                         # roll back with: heroku rollback vNN
```
