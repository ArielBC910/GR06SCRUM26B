# GR06SCRUM26B
Pomora · Aplicación web para organizar sesiones de estudio y descansos con la técnica Pomodoro.

## Desarrollo local

Requisitos de desarrollo: JDK 17 o superior y Maven 3.6.3 o superior.

```shell
mvn verify
mvn spring-boot:run
```

`mvn verify` compila y empaqueta Pomora, y verifica la conexión a la base de datos a través de JPA con una instancia H2 en memoria. Al iniciar la aplicación, H2 almacena los datos locales en `data/`, que está excluido de Git. El servidor usa el puerto 8080.

Azure Pipelines ejecuta la verificación de Maven en los pull requests dirigidos a `main`.
