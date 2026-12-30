-- V1: esquema inicial (spec 0021). Generado con Hibernate (ddl-auto=create) sobre MySQL 8 a partir
-- de las entidades al 07/12/2026 y limpiado para que corra igual en MySQL y en H2 (modo MySQL).
-- Sobre una base que ya existía (la demo), Flyway no ejecuta este archivo: hace baseline en la versión 1.

CREATE TABLE `administrator` (
  `id` bigint NOT NULL,
  PRIMARY KEY (`id`)
);

CREATE TABLE `assistance` (
  `date` date DEFAULT NULL,
  `input_hour` time(6) DEFAULT NULL,
  `client_id` bigint DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `staff_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKlie7jsnoc3ow2ep6q3o0g4skq` (`client_id`),
  KEY `FKqfy6k6q3ocalnvi5aqfbp3gg4` (`staff_id`)
);

CREATE TABLE `client` (
  `active` bit(1) NOT NULL,
  `height` double DEFAULT NULL,
  `target_fat_percentage` double DEFAULT NULL,
  `target_muscle_mass` double DEFAULT NULL,
  `target_weight` double DEFAULT NULL,
  `active_class_id` bigint DEFAULT NULL,
  `id` bigint NOT NULL,
  `routine_active_id` bigint DEFAULT NULL,
  `primary_goal` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKcmf69120jqktjgcprlwwlgjh2` (`active_class_id`),
  KEY `FKjqem5vd5t7jrlxsb2pjebyqfc` (`routine_active_id`)
);

CREATE TABLE `client_routine` (
  `active` bit(1) NOT NULL,
  `start_date` date DEFAULT NULL,
  `client_id` bigint DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `routine_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FK6jysegtc0mreu0bj8gvvdu3px` (`client_id`),
  KEY `FK2so7au1tmhnldq1cxyrh6jtmh` (`routine_id`)
);

CREATE TABLE `client_schedule` (
  `day_order` int DEFAULT NULL,
  `client_routine_id` bigint DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `assigned_day` enum('FRIDAY','MONDAY','SATURDAY','SUNDAY','THURSDAY','TUESDAY','WEDNESDAY') DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKckwwouhxiorkhxbmlgej2ctg3` (`client_routine_id`)
);

CREATE TABLE `clients_routines` (
  `client_id` bigint NOT NULL,
  `routine_id` bigint NOT NULL,
  KEY `FKbqx2v6d3bo9bvedoe7yg6164j` (`routine_id`),
  KEY `FK204qj2v1hs8aw691rythkacpr` (`client_id`)
);

CREATE TABLE `exercise` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `description` varchar(255) DEFAULT NULL,
  `muscle_group` varchar(255) DEFAULT NULL,
  `name` varchar(255) DEFAULT NULL,
  `exercise_type` enum('ABDOMINALES','CARDIO_HIIT','CARDIO_LISS','FLEXIBILIDAD','FUERZA_PESAS') DEFAULT NULL,
  PRIMARY KEY (`id`)
);

CREATE TABLE `exercise_log` (
  `date` date DEFAULT NULL,
  `is_liss_cardio` bit(1) NOT NULL,
  `reps_achieved` int DEFAULT NULL,
  `sets_achieved` int DEFAULT NULL,
  `time_in_seconds` double DEFAULT NULL,
  `weight` double DEFAULT NULL,
  `client_id` bigint DEFAULT NULL,
  `exercise_id` bigint DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `notes` varchar(500) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKshm55rwlbeda427q78lkhyjma` (`client_id`),
  KEY `FKsrkivl5d9diue4g6fc6ffiie0` (`exercise_id`)
);

CREATE TABLE `group_class` (
  `capacity` int NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `professor_id` bigint DEFAULT NULL,
  `routine_id` bigint DEFAULT NULL,
  `space_id` bigint DEFAULT NULL,
  `class_name` varchar(255) DEFAULT NULL,
  `day_of_week` varchar(255) DEFAULT NULL,
  `end_time` varchar(255) DEFAULT NULL,
  `start_time` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FK12kh705wkiqjaq9rk52i91goj` (`professor_id`),
  KEY `FK9mf34uede13mpvt5lh60mbd7h` (`routine_id`),
  KEY `FKno0onu5tsqjnb8l6oa1novswy` (`space_id`)
);

CREATE TABLE `group_class_days_of_week` (
  `group_class_id` bigint NOT NULL,
  `day_of_week` varchar(255) DEFAULT NULL,
  KEY `FKnoe49jx9ne4xiydsdq2a25yk3` (`group_class_id`)
);

CREATE TABLE `gym_space` (
  `active` bit(1) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`)
);

CREATE TABLE `meal_log` (
  `calories` int DEFAULT NULL,
  `date` date DEFAULT NULL,
  `healthy_snack_replaced` bit(1) NOT NULL,
  `protein_grams` int DEFAULT NULL,
  `client_id` bigint DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `description` varchar(500) DEFAULT NULL,
  `meal_type` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKe1hcxsks5b83lvda98n22grwe` (`client_id`)
);

CREATE TABLE `monthly_type` (
  `duration_days` int NOT NULL,
  `price` double NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `type` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`)
);

CREATE TABLE `nutrition_plan` (
  `active` bit(1) NOT NULL,
  `carbs_grams` int DEFAULT NULL,
  `daily_calories` int DEFAULT NULL,
  `fat_grams` int DEFAULT NULL,
  `protein_grams` int DEFAULT NULL,
  `client_id` bigint DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `guidelines` varchar(1000) DEFAULT NULL,
  `name` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKlan7xmaylhj4b9nydxkbviflg` (`client_id`)
);

CREATE TABLE `payment` (
  `amount` double NOT NULL,
  `date` date DEFAULT NULL,
  `client_id` bigint DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `monthly_type_id` bigint DEFAULT NULL,
  `professor_id` bigint DEFAULT NULL,
  `payment_type` enum('MONTHLY','PRODUCTS') DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FK3fpanu7q9tijfio491vu0fd0r` (`client_id`),
  KEY `FKi88fjo0mga06kjg3h1hs6cyc7` (`monthly_type_id`),
  KEY `FKme5gpcxkwf9y2jsmid7m1ln66` (`professor_id`)
);

CREATE TABLE `payment_product` (
  `quantity` int NOT NULL,
  `unit_price` double DEFAULT NULL,
  `client_id` bigint DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `payment_id` bigint DEFAULT NULL,
  `product_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKa4lfq5bb85re29cs4jadygokm` (`client_id`),
  KEY `FKsnajhrrn346ot4u0t2x8dm9b4` (`payment_id`),
  KEY `FKkbpitwe3piwaxcqdlcpmtpu5a` (`product_id`)
);

CREATE TABLE `person` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `dni` varchar(255) DEFAULT NULL,
  `email` varchar(255) DEFAULT NULL,
  `last_name` varchar(255) DEFAULT NULL,
  `name` varchar(255) DEFAULT NULL,
  `password` varchar(255) DEFAULT NULL,
  `phone` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`)
);

CREATE TABLE `physical_record` (
  `date` date DEFAULT NULL,
  `fat_percentage` double DEFAULT NULL,
  `height` double DEFAULT NULL,
  `muscle_mass` double DEFAULT NULL,
  `weight` double DEFAULT NULL,
  `client_id` bigint DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `notes` varchar(500) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKenxrawoi0g2cygpp7tkf25d8y` (`client_id`)
);

CREATE TABLE `product` (
  `price` double NOT NULL,
  `stock` int NOT NULL,
  `administrator_id` bigint DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `product_name` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FK5oj1m10j746bk6g8cqn30eikx` (`administrator_id`)
);

CREATE TABLE `professor` (
  `active` bit(1) NOT NULL,
  `id` bigint NOT NULL,
  PRIMARY KEY (`id`)
);

CREATE TABLE `routine` (
  `active` bit(1) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `goal` varchar(255) DEFAULT NULL,
  `name` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`)
);

CREATE TABLE `routine_day` (
  `day_order` int DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `routine_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKevx6r2ps0l7pk5xanqynfiywc` (`routine_id`)
);

CREATE TABLE `routine_exercise` (
  `duration_minutes` int DEFAULT NULL,
  `repetitions` int NOT NULL,
  `sets` int NOT NULL,
  `weight` double DEFAULT NULL,
  `exercise_id` bigint DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `routine_day_id` bigint DEFAULT NULL,
  `cardio_intensity` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKsn88y4ra5dickg7y7x3ouhykf` (`exercise_id`),
  KEY `FKneufklg8ot7gwb7vqwppms0ij` (`routine_day_id`)
);

CREATE TABLE `supplement_log` (
  `creatine_taken` bit(1) NOT NULL,
  `date` date DEFAULT NULL,
  `protein_taken` bit(1) NOT NULL,
  `client_id` bigint DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `notes` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKiob6kwjxwa1mv95n7asdgivdv` (`client_id`)
);

CREATE TABLE `water_log` (
  `date` date DEFAULT NULL,
  `milliliters` int DEFAULT NULL,
  `target_milliliters` int DEFAULT NULL,
  `client_id` bigint DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `notes` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FK3gcr46c98vo8l3eqyenwimka0` (`client_id`)
);

-- Claves foráneas al final: las tablas se crean en orden alfabético.
ALTER TABLE `administrator` ADD CONSTRAINT `FKal7apt0upmj104giewnf79mt0` FOREIGN KEY (`id`) REFERENCES `person` (`id`);
ALTER TABLE `assistance` ADD CONSTRAINT `FKlie7jsnoc3ow2ep6q3o0g4skq` FOREIGN KEY (`client_id`) REFERENCES `client` (`id`);
ALTER TABLE `assistance` ADD CONSTRAINT `FKqfy6k6q3ocalnvi5aqfbp3gg4` FOREIGN KEY (`staff_id`) REFERENCES `person` (`id`);
ALTER TABLE `client` ADD CONSTRAINT `FKcmf69120jqktjgcprlwwlgjh2` FOREIGN KEY (`active_class_id`) REFERENCES `group_class` (`id`);
ALTER TABLE `client` ADD CONSTRAINT `FKjqem5vd5t7jrlxsb2pjebyqfc` FOREIGN KEY (`routine_active_id`) REFERENCES `routine` (`id`);
ALTER TABLE `client` ADD CONSTRAINT `FKr1e0j10i9v9i52l6tqfa69nj0` FOREIGN KEY (`id`) REFERENCES `person` (`id`);
ALTER TABLE `client_routine` ADD CONSTRAINT `FK2so7au1tmhnldq1cxyrh6jtmh` FOREIGN KEY (`routine_id`) REFERENCES `routine` (`id`);
ALTER TABLE `client_routine` ADD CONSTRAINT `FK6jysegtc0mreu0bj8gvvdu3px` FOREIGN KEY (`client_id`) REFERENCES `client` (`id`);
ALTER TABLE `client_schedule` ADD CONSTRAINT `FKckwwouhxiorkhxbmlgej2ctg3` FOREIGN KEY (`client_routine_id`) REFERENCES `client_routine` (`id`);
ALTER TABLE `clients_routines` ADD CONSTRAINT `FK204qj2v1hs8aw691rythkacpr` FOREIGN KEY (`client_id`) REFERENCES `client` (`id`);
ALTER TABLE `clients_routines` ADD CONSTRAINT `FKbqx2v6d3bo9bvedoe7yg6164j` FOREIGN KEY (`routine_id`) REFERENCES `routine` (`id`);
ALTER TABLE `exercise_log` ADD CONSTRAINT `FKshm55rwlbeda427q78lkhyjma` FOREIGN KEY (`client_id`) REFERENCES `client` (`id`);
ALTER TABLE `exercise_log` ADD CONSTRAINT `FKsrkivl5d9diue4g6fc6ffiie0` FOREIGN KEY (`exercise_id`) REFERENCES `exercise` (`id`);
ALTER TABLE `group_class` ADD CONSTRAINT `FK12kh705wkiqjaq9rk52i91goj` FOREIGN KEY (`professor_id`) REFERENCES `professor` (`id`);
ALTER TABLE `group_class` ADD CONSTRAINT `FK9mf34uede13mpvt5lh60mbd7h` FOREIGN KEY (`routine_id`) REFERENCES `routine` (`id`);
ALTER TABLE `group_class` ADD CONSTRAINT `FKno0onu5tsqjnb8l6oa1novswy` FOREIGN KEY (`space_id`) REFERENCES `gym_space` (`id`);
ALTER TABLE `group_class_days_of_week` ADD CONSTRAINT `FKnoe49jx9ne4xiydsdq2a25yk3` FOREIGN KEY (`group_class_id`) REFERENCES `group_class` (`id`);
ALTER TABLE `meal_log` ADD CONSTRAINT `FKe1hcxsks5b83lvda98n22grwe` FOREIGN KEY (`client_id`) REFERENCES `client` (`id`);
ALTER TABLE `nutrition_plan` ADD CONSTRAINT `FKlan7xmaylhj4b9nydxkbviflg` FOREIGN KEY (`client_id`) REFERENCES `client` (`id`);
ALTER TABLE `payment` ADD CONSTRAINT `FK3fpanu7q9tijfio491vu0fd0r` FOREIGN KEY (`client_id`) REFERENCES `client` (`id`);
ALTER TABLE `payment` ADD CONSTRAINT `FKi88fjo0mga06kjg3h1hs6cyc7` FOREIGN KEY (`monthly_type_id`) REFERENCES `monthly_type` (`id`);
ALTER TABLE `payment` ADD CONSTRAINT `FKme5gpcxkwf9y2jsmid7m1ln66` FOREIGN KEY (`professor_id`) REFERENCES `professor` (`id`);
ALTER TABLE `payment_product` ADD CONSTRAINT `FKa4lfq5bb85re29cs4jadygokm` FOREIGN KEY (`client_id`) REFERENCES `client` (`id`);
ALTER TABLE `payment_product` ADD CONSTRAINT `FKkbpitwe3piwaxcqdlcpmtpu5a` FOREIGN KEY (`product_id`) REFERENCES `product` (`id`);
ALTER TABLE `payment_product` ADD CONSTRAINT `FKsnajhrrn346ot4u0t2x8dm9b4` FOREIGN KEY (`payment_id`) REFERENCES `payment` (`id`);
ALTER TABLE `physical_record` ADD CONSTRAINT `FKenxrawoi0g2cygpp7tkf25d8y` FOREIGN KEY (`client_id`) REFERENCES `client` (`id`);
ALTER TABLE `product` ADD CONSTRAINT `FK5oj1m10j746bk6g8cqn30eikx` FOREIGN KEY (`administrator_id`) REFERENCES `administrator` (`id`);
ALTER TABLE `professor` ADD CONSTRAINT `FK1u78sqnw3oy68swp9gwi0qfq6` FOREIGN KEY (`id`) REFERENCES `person` (`id`);
ALTER TABLE `routine_day` ADD CONSTRAINT `FKevx6r2ps0l7pk5xanqynfiywc` FOREIGN KEY (`routine_id`) REFERENCES `routine` (`id`);
ALTER TABLE `routine_exercise` ADD CONSTRAINT `FKneufklg8ot7gwb7vqwppms0ij` FOREIGN KEY (`routine_day_id`) REFERENCES `routine_day` (`id`);
ALTER TABLE `routine_exercise` ADD CONSTRAINT `FKsn88y4ra5dickg7y7x3ouhykf` FOREIGN KEY (`exercise_id`) REFERENCES `exercise` (`id`);
ALTER TABLE `supplement_log` ADD CONSTRAINT `FKiob6kwjxwa1mv95n7asdgivdv` FOREIGN KEY (`client_id`) REFERENCES `client` (`id`);
ALTER TABLE `water_log` ADD CONSTRAINT `FK3gcr46c98vo8l3eqyenwimka0` FOREIGN KEY (`client_id`) REFERENCES `client` (`id`);
