This is an implementation of a users management system with rate-limit implementation, which has beeb given by Vicarius as home assignment for senior backend developer.
This application uses MySQL as DB and it is required to run the compose.yaml to start the dockerized MySQL container.
The MySQL DB can be view via PHPMyAdmnin: http://localhost:8080/index.php?route=/database/structure&db=users_db
It can also be connect to MySQL workbench using:
- host: mysql
- user: root
- password: root
