# Cardice
Projecte de cardice

## Connexió amb MySQL

El backend es connecta per defecte a una base de dades MySQL local anomenada
`cardice`, amb l'usuari `root` i la contrasenya buida. La base de dades es crea
automàticament si l'usuari té permisos per fer-ho.

Si MySQL utilitza altres credencials, configura-les abans d'arrencar el
backend:

```powershell
$env:DB_URL = "jdbc:mysql://localhost:3306/cardice?createDatabaseIfNotExist=true&serverTimezone=UTC"
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "la_teua_contrasenya"
.\mvnw.cmd spring-boot:run
```

L'endpoint per consultar els jocs és `GET http://localhost:8080/games`.


## API

Tots els endpoints, excepte `/auth/register`, `/auth/login`,
`/auth/forgot-password` i `/auth/reset-password`, necessiten la capçalera
`Authorization: Bearer <token>` (el token el retornen el registre i el login).

| Mètode | Ruta | Descripció |
| --- | --- | --- |
| POST | `/auth/register`, `/auth/login`, `/auth/logout` | Registre, inici i tancament de sessió |
| POST | `/auth/forgot-password`, `/auth/reset-password` | Recuperar la contrasenya amb un codi |
| POST | `/me/devices`, `/me/devices/unregister` | Registrar / oblidar el mòbil per a notificacions |
| GET / PUT | `/me` | Perfil propi (nom d'usuari i descripció) |
| GET / POST | `/me/games` | Col·lecció de jocs de l'usuari / afegir joc |
| DELETE | `/me/games/{id}` | Treure un joc de la col·lecció |
| GET | `/users/search?q=` | Cercar usuaris pel nom |
| GET | `/me/friends` | Llistar amics |
| POST / DELETE | `/me/friends/{userId}` | Afegir / eliminar amic (amistat mútua) |
| GET / POST | `/matches` | Partides on participes / crear partida amb resultat |
| GET / PUT / DELETE | `/matches/{id}` | Consultar, editar (només el creador) o esborrar |
| POST | `/matches/{id}/players` | Afegir un amic a una partida existent |
| GET | `/games` | Catàleg compartit de jocs (suggeriments) |

## Cerca de jocs a BoardGameGeek

`GET /bgg/search?q=` consulta l'API de BoardGameGeek des del backend. Cal registrar l'aplicació a
<https://boardgamegeek.com/applications> i passar el token per variable d'entorn (mai dins del codi):

```powershell
$env:BGG_TOKEN = "el_teu_token"
.\mvnw.cmd spring-boot:run
```

També es pot posar a `secrets.properties` (no es puja a git) i reiniciar el backend:

```properties
bgg.token=el_teu_token
```

La cerca retorna foto, títol, any i autor; `GET /bgg/games/{id}` retorna la fitxa completa.

Sense `BGG_TOKEN` l'endpoint respon 503 i l'app només permet afegir jocs propis. Les dades de BGG són
només per a ús **no comercial** i cal citar-ne la font.

## Recuperació de contrasenya

`/auth/forgot-password` `{email}` envia un codi de 6 xifres (caduca als 15 minuts, 5 intents).
`/auth/reset-password` `{email, code, password}` posa la contrasenya nova i tanca totes les sessions.

Sense servidor de correu, **el codi s'escriu al log del backend** (`[CORREU NO CONFIGURAT]`). Per enviar correus
de veritat, crea `secrets.properties` al costat del `pom.xml` (no es puja a git):

```properties
spring.mail.host=smtp.gmail.com
spring.mail.port=587
spring.mail.username=...
spring.mail.password=...
spring.mail.properties.mail.smtp.auth=true
spring.mail.properties.mail.smtp.starttls.enable=true
app.mail.from=...
```

## Notificacions push

S'avisa quan t'afigen a una partida o com a amic. Cal un projecte de Firebase amb una app Android
`com.cardice.app`:

1. Clau del compte de servei: `firebase-service-account.json` al costat del `pom.xml`.
2. `google-services.json`: a `cardice-ionic/android/app/`.
3. Reinicia el backend i Vite, i torna a compilar l'app.

Sense estos fitxers les notificacions queden apagades i la resta funciona igual.

### Catàleg de jocs (CSV de BoardGameGeek)

Deixa `boardgames_ranks.csv` (el volcat de BGG) a l'arrel del backend. La primera vegada que s'arrenca amb la
taula `catalog_game` buida, s'importa en segon pla (uns 180.000 jocs). `GET /bgg/search?q=` el fa servir en lloc
de l'API de BGG, així que no cal token ni hi ha límit de peticions. Les expansions no surten a la cerca. El CSV no
té foto ni autor, i la fitxa només mostra nom, any i nota; amb `BGG_TOKEN` la fitxa completa es demana a BGG.
Per tornar a importar, buida la taula `catalog_game` i reinicia. El fitxer no es puja a git.
