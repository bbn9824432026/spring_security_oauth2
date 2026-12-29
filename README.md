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

## Lab 3: Protect an API with a resource server

The resource server is a separate application. It accepts access tokens and
validates their signature, issuer, and time-based claims using Keycloak's public
keys. It does not need a client secret or a database.

Keep Keycloak running, then start the API in a new terminal:

```bash
mvn -f resource-server/pom.xml spring-boot:run
```

In another terminal, try:

```bash
curl -i http://localhost:8081/api/public
curl -i http://localhost:8081/api/hello
curl -i -H 'Authorization: Bearer invalid' http://localhost:8081/api/hello
```

The public endpoint returns `200`; the protected endpoint returns `401`
without a token or with an invalid token.

### Try a valid access token

For this first API experiment, use a separate machine-to-machine client:

1. In Keycloak's `learning` realm, create an OpenID Connect client named
   `api-test-client`.
2. Turn **Client authentication** and **Service accounts roles** on. Turn
   **Standard flow** off and save.
3. Copy the secret from its **Credentials** tab.

In a terminal, enter that secret when prompted:

```bash
read -rs -p "API test client secret: " API_CLIENT_SECRET; echo
ACCESS_TOKEN=$(curl -fsS -u "api-test-client:$API_CLIENT_SECRET" \
  -d 'grant_type=client_credentials' \
  http://localhost:8180/realms/learning/protocol/openid-connect/token \
  | python3 -c 'import json,sys; print(json.load(sys.stdin)["access_token"])')
unset API_CLIENT_SECRET
curl -i -H "Authorization: Bearer $ACCESS_TOKEN" http://localhost:8081/api/hello
unset ACCESS_TOKEN
```

The response should be `200` with the service account's subject. This token
represents the client, not `learner`; a later lab will call the API on behalf
of a signed-in user. Treat the token and secret like passwords.

This introductory configuration does **not** check the token's audience. Before
production, configure an API-specific audience in Keycloak and validate it in
the resource server, as well as configuring appropriate scopes or roles.

## Lab 4: Call the API as the signed-in user

1. Keep Keycloak and the resource server running.
2. Restart the Spring client using the command in Lab 2 so it loads the new code.
3. Open http://localhost:8080/ and sign in as `learner`.
4. Open http://localhost:8080/call-api.

You should see the API's JSON response. Its `subject` should match the subject
shown at http://localhost:8080/. The client retrieves the access token from
Spring Security's authorized client, then sends it **server-to-server** in the
`Authorization: Bearer ...` header. The API validates the token; the browser
does not receive it.

Unlike the Lab 3 service-account token, this token represents the signed-in
user. If the API is stopped, the call fails. If the token expires, Spring can
use a refresh token when available; otherwise sign in again.

As in Lab 3, this local example does not validate audience or enforce API
scopes or roles. Do not use it as-is in production.

## Lab 5: Compare ID and access tokens

Restart both Spring applications so they load the changes from this lab.
With Keycloak running, sign in at http://localhost:8080/ and visit
http://localhost:8080/token-info. The page shows selected claims, not raw tokens.

The client reads ID token claims from the authenticated user and asks the
resource server for selected claims from the validated access token. Compare:

- **subject** (`sub`): who the token represents. The subjects should match.
- **issuer** (`iss`): the Keycloak realm that issued the tokens.
- **audience** (`aud`): the intended recipient. The ID token is for
  `spring-client`; the access token's audience can differ depending on
  Keycloak configuration.
- **expiresAt** (`exp`): when each token expires.
- **scope**: access granted in the access token.

An ID token tells the client about authentication; an access token is presented
to the API. Never use an ID token as an API access token or paste real tokens
into an online decoder. Although the API displays the access token's audience,
it does not yet validate that audience; this is a learning-only configuration.

## Lab 6: Scopes and roles

The API now has two additional endpoints:

- `/api/profile` requires `SCOPE_profile`. Spring maps the access token's
  `profile` scope to this authority. We reuse the scope already requested in
  Lab 2 to demonstrate the mechanism; real APIs should define their own scopes.
- `/api/admin` requires `ROLE_api-admin`. Our resource server maps Keycloak's
  `realm_access.roles` claim to `ROLE_` authorities.

Restart both Spring apps and sign in as `learner`. Visit
http://localhost:8080/call-api/profile: it should return `200`. Visit
http://localhost:8080/call-api/admin: it should return `403`, provided the
user does not already have the `api-admin` role.

Now assign the role:

1. In Keycloak's `learning` realm, select **Realm roles** and create
   `api-admin`.
2. Select **Users** → `learner` → **Role mapping** → **Assign role**, then
   assign `api-admin`.
3. Restart the Spring client and sign in again to obtain a new access token.
   Visit http://localhost:8080/call-api/admin; it should now return `200`.

The role must appear under `realm_access.roles` in the access token. If it
doesn't, check that `spring-client` has Keycloak's `roles` client scope and
its realm-role mapper enabled.

`401` means authentication failed or is missing. `403` means a valid token
was accepted, but it lacks the required scope or role. Roles and scopes are
checked from the token, so changing a role does not change an existing token.
Audience validation is still required before production.

## Lab 7: Logout and sessions

In Keycloak's `learning` realm, open **Clients** → `spring-client` → **Settings**
and add `http://localhost:8080/signed-out` under **Valid post logout redirect
URIs**. Save and restart the Spring client.

1. Sign in at http://localhost:8080/.
2. Visit http://localhost:8080/logout and confirm the logout form.
3. Keycloak ends its login session and redirects you to `/signed-out`.
4. Visit http://localhost:8080/ again and sign in.

Spring's logout is a CSRF-protected POST: it clears the local security context
and session, then redirects the browser to Keycloak's OIDC logout endpoint.
This may also affect single sign-on for other applications using that Keycloak
session. If Keycloak shows a confirmation screen, confirm it.

Logging out does not necessarily invalidate a JWT already issued to another
caller. This resource server validates JWTs locally, so an access token may
remain usable until it expires. Do not rely on logout alone for immediate
revocation.
