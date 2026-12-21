# Deploying the engine to Heroku (minimum spec)

| Item | Choice | Approx. cost |
|---|---|---|
| Dyno | 1 × **Eco** (512 MB, sleeps after 30 min idle) | $5/month Eco plan (1000 dyno-hours shared by all Eco apps) |
| Database | **Heroku Postgres `essential-0`** (1 GB, 20 connections) | ~$5/month |
| Build | Heroku Gradle buildpack (`system.properties` pins Java 21, `./gradlew stage` builds the boot jar) | — |
| Deploy | GitHub Actions: tests, then `git push` to Heroku, then a smoke test | — |

> Upgrade path: an Eco dyno sleeps when idle, so the first request after idle waits for Spring Boot to boot
> (roughly 20–40 s). If that hurts, run `heroku ps:type web=basic` ($7/month, never sleeps). Nothing else changes.

## 1. One-time setup (run on your machine)

```sh
heroku login
heroku create <app-name> --region eu --stack heroku-24   # EU is the closest Common Runtime region to Indonesia
heroku buildpacks:set heroku/gradle -a <app-name>
heroku addons:create heroku-postgresql:essential-0 -a <app-name>
heroku ps:type web=eco -a <app-name>                     # requires the Eco plan on the account
```

The Postgres add-on sets `DATABASE_URL`. At dyno start the JVM buildpack derives `JDBC_DATABASE_URL`,
`JDBC_DATABASE_USERNAME` and `JDBC_DATABASE_PASSWORD` (with SSL) from it, so **no database config vars are needed**.
Flyway creates the `engine` schema and tables on the first boot.

### Config vars
The app has **no secrets in the repo**. Set them as config vars:

```sh
heroku config:set -a <app-name> \
  JWT_SECRET="$(openssl rand -base64 64 | tr -d '\n')" \
  MAIL_USERNAME='<gmail-address>' \
  MAIL_PASSWORD='<gmail-app-password>' \
  FRONTEND_BASE_URL='https://<frontend-domain>' \
  DB_POOL_SIZE=5
```

| Var | Required | Purpose |
|---|---|---|
| `DATABASE_URL` | set by the add-on | Heroku Postgres. The `JDBC_DATABASE_*` vars are derived from it automatically. Set them yourself only to use an external DB. |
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
* Once any data you need is copied over (see the end of this doc), delete the Neon project. Its password leaked in git history.

## 3. Create the first admin (for the backoffice endpoints)
Admins move orders through the statuses and mark COD payments as paid (`/v1/backoffice/orders`). Register the user normally, then run `heroku pg:psql -a <app-name>` and:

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
heroku pg:info -a <app-name>                          # DB size / connections
heroku pg:backups:capture -a <app-name>               # manual backup (essential plans have no scheduled backups by default)
```

## Moving data from the old Neon database (optional)
```sh
pg_dump --no-owner --no-acl --schema=engine "<old-neon-connection-string>" > engine.sql
heroku pg:psql -a <app-name> < engine.sql             # do this BEFORE the first boot, or reset the DB first:
# heroku pg:reset -a <app-name> --confirm <app-name>
```
