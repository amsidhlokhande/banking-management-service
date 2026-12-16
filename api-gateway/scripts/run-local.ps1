$env:JIB_SKIP = "true"
$env:SPRING_PROFILES_ACTIVE = "dev"
mvn spring-boot:run
