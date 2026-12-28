# Keycloak and Spring Security labs

## Lab 1: Run Keycloak locally

Keycloak is the authorization server. It authenticates users and issues tokens.
A realm isolates the users and applications for a project. Later, a Spring
OAuth2 client will sign users in, and a Spring resource server will protect an
API using access tokens.

This lab uses Keycloak in development mode with its built-in development
database. It does not need Docker or a separate database server.

From the project directory, start Keycloak with Java 25:

```bash
export JAVA_HOME=/lib/jvm/jdk-25.0.1
export PATH="$JAVA_HOME/bin:$PATH"
.local/keycloak-26.8.4/bin/kc.sh start-dev --http-host=127.0.0.1 --http-port=8180
```

1. Open http://localhost:8180/ and create the initial administrator account.
2. Open the Admin Console and sign in.
3. Create a realm named `learning`.
4. In that realm, create a user named `learner`. Under **Credentials**, set a
   password and turn **Temporary** off.
5. Open http://localhost:8180/realms/learning/account and sign in as `learner`.

Leave Keycloak running while doing the later labs. Press `Ctrl+C` to stop it.
Development mode and local credentials are for learning, not production.

If the local distribution is missing, download it from the official Keycloak
site and extract it under `.local`:

```bash
mkdir -p .local
curl -fL -o .local/keycloak-26.8.4.tar.gz https://github.com/keycloak/keycloak/releases/download/26.8.4/keycloak-26.8.4.tar.gz
tar -xzf .local/keycloak-26.8.4.tar.gz -C .local
```

## Lab 2: Sign in with a Spring OAuth2 client

Keep Keycloak running, then in the `learning` realm:

1. Select **Clients** → **Create client**.
2. Select **OpenID Connect** and set the client ID to `spring-client`.
3. Turn **Client authentication** on and ensure **Standard flow** is enabled.
4. Set **Valid redirect URIs** to
   `http://localhost:8080/login/oauth2/code/keycloak`, then save.
5. On the client's **Credentials** tab, find the client secret. Do not commit
   it to the repository.

In a new terminal, from the project directory:

```bash
read -rs -p "Keycloak client secret: " KEYCLOAK_CLIENT_SECRET; echo
export KEYCLOAK_CLIENT_SECRET
mvn -f oauth2-client/pom.xml spring-boot:run
```

Visit http://localhost:8080/. Sign in as `learner`; the app displays a message
and your Keycloak user ID. Press `Ctrl+C` to stop the Spring app.

Spring redirects your browser to Keycloak for authentication. Keycloak returns
an authorization code to the redirect URI, and Spring exchanges that code for
tokens. The `openid` scope enables OpenID Connect login; Spring uses the
realm's issuer URI to discover Keycloak's endpoints. The client secret stays
on the server and is not sent to your browser.
