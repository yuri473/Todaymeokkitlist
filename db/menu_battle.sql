-- MySQL dump 10.13  Distrib 8.0.36, for Linux (x86_64)
--
-- Host: localhost    Database: menu_battle_build
-- ------------------------------------------------------
-- Server version	8.0.36-2ubuntu3

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Table structure for table `app_user`
--

DROP TABLE IF EXISTS `app_user`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `app_user` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `username` varchar(24) NOT NULL,
  `display_name` varchar(20) NOT NULL,
  `password_hash` varchar(100) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `username` (`username`)
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `app_user`
--

LOCK TABLES `app_user` WRITE;
/*!40000 ALTER TABLE `app_user` DISABLE KEYS */;
INSERT INTO `app_user` VALUES (1,'demo1','민지','$2a$10$uQYz4f4NFia9ovw5ljkDcOeF3qSk1Lm93dUp0MTbrlygijZxztMnC'),(2,'demo2','준호','$2a$10$Qth9.mQe57ontKeqb6me/O4Z9AN86rzd6H9.KM7QFsPlCnGB3rOla'),(3,'demo3','수아','$2a$10$uCSROw5gI/bLKa9s1pGpOu9f8j/SwmhHAKaVNP1YENDVE9oL6HXhi');
/*!40000 ALTER TABLE `app_user` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `ballot`
--

DROP TABLE IF EXISTS `ballot`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ballot` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `room_id` bigint NOT NULL,
  `phase_id` bigint NOT NULL,
  `participant_id` bigint NOT NULL,
  `submitted_at` datetime(6) NOT NULL,
  `nickname_snapshot` varchar(20) NOT NULL,
  `payload` json NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `phase_id` (`phase_id`,`participant_id`),
  KEY `room_id` (`room_id`,`phase_id`),
  KEY `room_id_2` (`room_id`,`participant_id`),
  CONSTRAINT `ballot_ibfk_1` FOREIGN KEY (`room_id`, `phase_id`) REFERENCES `room_phase` (`room_id`, `id`),
  CONSTRAINT `ballot_ibfk_2` FOREIGN KEY (`room_id`, `participant_id`) REFERENCES `participant` (`room_id`, `id`)
) ENGINE=InnoDB AUTO_INCREMENT=37 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `ballot`
--

LOCK TABLES `ballot` WRITE;
/*!40000 ALTER TABLE `ballot` DISABLE KEYS */;
INSERT INTO `ballot` VALUES (1,1,1,1,'2026-12-08 12:16:04.529000','민지','{\"menuIds\": [14, 21]}'),(2,1,1,2,'2026-12-08 12:16:04.677000','준호','{\"menuIds\": [17]}'),(3,1,1,3,'2026-12-08 12:16:04.739000','수아','{\"menuIds\": []}'),(4,1,2,1,'2026-12-08 12:16:04.827000','민지','{\"vetoes\": []}'),(5,1,2,2,'2026-12-08 12:16:04.882000','준호','{\"vetoes\": []}'),(6,1,2,3,'2026-12-08 12:16:04.929000','수아','{\"vetoes\": []}'),(7,1,3,1,'2026-12-08 12:16:05.029000','민지','{\"menuId\": 14}'),(8,1,3,2,'2026-12-08 12:16:05.075000','준호','{\"menuId\": 14}'),(9,1,3,3,'2026-12-08 12:16:05.114000','수아','{\"menuId\": 17}'),(10,2,4,4,'2026-12-08 12:16:05.378000','민지','{\"menuIds\": [22, 42]}'),(11,2,4,5,'2026-12-08 12:16:05.420000','준호','{\"menuIds\": [23]}'),(12,2,4,6,'2026-12-08 12:16:05.461000','수아','{\"menuIds\": [22]}'),(13,2,5,4,'2026-12-08 12:16:05.511000','민지','{\"vetoes\": [{\"menuId\": 22, \"reason\": \"CANNOT_EAT\"}, {\"menuId\": 23, \"reason\": \"PREFERENCE\"}]}'),(14,2,5,5,'2026-12-08 12:16:05.558000','준호','{\"vetoes\": []}'),(15,2,5,6,'2026-12-08 12:16:05.595000','수아','{\"vetoes\": []}'),(16,3,6,7,'2026-12-08 12:16:05.815000','민지','{\"menuIds\": [56, 59]}'),(17,3,6,8,'2026-12-08 12:16:05.855000','준호','{\"menuIds\": [59]}'),(18,3,6,9,'2026-12-08 12:16:05.891000','수아','{\"menuIds\": [45]}'),(19,3,7,7,'2026-12-08 12:16:05.934000','민지','{\"vetoes\": [{\"menuId\": 45, \"reason\": \"PREFERENCE\"}]}'),(20,3,7,8,'2026-12-08 12:16:05.969000','준호','{\"vetoes\": []}'),(21,3,7,9,'2026-12-08 12:16:06.043000','수아','{\"vetoes\": []}'),(22,3,8,7,'2026-12-08 12:16:06.100000','민지','{\"menuId\": 59}'),(23,3,8,8,'2026-12-08 12:16:06.126000','준호','{\"menuId\": 59}'),(24,3,8,9,'2026-12-08 12:16:06.150000','수아','{\"menuId\": 56}'),(25,4,9,10,'2026-12-08 12:16:06.312000','민지','{\"menuIds\": [65]}'),(26,4,9,11,'2026-12-08 12:16:06.333000','준호','{\"menuIds\": [68]}'),(27,4,9,12,'2026-12-08 12:16:06.362000','수아','{\"menuIds\": [73]}'),(28,4,10,10,'2026-12-08 12:16:06.399000','민지','{\"vetoes\": [{\"menuId\": 68, \"reason\": \"PREFERENCE\"}, {\"menuId\": 73, \"reason\": \"CANNOT_EAT\"}]}'),(29,4,10,11,'2026-12-08 12:16:06.423000','준호','{\"vetoes\": []}'),(30,4,10,12,'2026-12-08 12:16:06.445000','수아','{\"vetoes\": []}'),(31,5,11,13,'2026-12-08 12:16:06.606000','민지','{\"menuIds\": [94, 95]}'),(32,5,11,14,'2026-12-08 12:16:06.630000','준호','{\"menuIds\": []}'),(33,5,11,15,'2026-12-08 12:16:06.653000','수아','{\"menuIds\": [90]}'),(34,5,12,13,'2026-12-08 12:16:06.690000','민지','{\"vetoes\": [{\"menuId\": 90, \"reason\": \"PREFERENCE\"}, {\"menuId\": 94, \"reason\": \"PREFERENCE\"}]}'),(35,5,12,14,'2026-12-08 12:16:06.715000','준호','{\"vetoes\": []}'),(36,5,12,15,'2026-12-08 12:16:06.739000','수아','{\"vetoes\": []}');
/*!40000 ALTER TABLE `ballot` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `battle_room`
--

DROP TABLE IF EXISTS `battle_room`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `battle_room` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `code` char(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  `group_id` bigint DEFAULT NULL,
  `title` varchar(40) NOT NULL,
  `host_participant_id` bigint DEFAULT NULL,
  `state` varchar(24) NOT NULL,
  `state_version` int NOT NULL DEFAULT '0',
  `created_at` datetime(6) NOT NULL,
  `last_activity_at` datetime(6) NOT NULL,
  `phase_due_at` datetime(6) DEFAULT NULL,
  `closed_at` datetime(6) DEFAULT NULL,
  `close_reason` varchar(24) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `code` (`code`),
  KEY `room_expiry` (`state`,`last_activity_at`),
  KEY `room_timer` (`phase_due_at`),
  KEY `group_history` (`group_id`,`closed_at`),
  KEY `id` (`id`,`host_participant_id`),
  CONSTRAINT `battle_room_ibfk_1` FOREIGN KEY (`group_id`) REFERENCES `menu_group` (`id`),
  CONSTRAINT `battle_room_ibfk_2` FOREIGN KEY (`id`, `host_participant_id`) REFERENCES `participant` (`room_id`, `id`)
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `battle_room`
--

LOCK TABLES `battle_room` WRITE;
/*!40000 ALTER TABLE `battle_room` DISABLE KEYS */;
INSERT INTO `battle_room` VALUES (1,'JEEJ76EAESZZMP2T',1,'동아리 회식',1,'CLOSED',19,'2026-12-08 12:16:04.199000','2026-12-08 12:16:05.114000',NULL,'2026-12-08 12:16:05.114000','DECIDED'),(2,'DJ2EZVK6F8BXM9SW',1,'시험 끝난 날',4,'CLOSED',14,'2026-12-08 12:16:05.171000','2026-12-08 12:16:05.595000',NULL,'2026-12-08 12:16:05.595000','DECIDED'),(3,'S6XG1WQS4S3QC3WT',1,'금요일 저녁',7,'CLOSED',19,'2026-12-08 12:16:05.643000','2026-12-08 12:16:06.150000',NULL,'2026-12-08 12:16:06.150000','DECIDED'),(4,'TBNQPQS1DKHM3RSM',1,'점심 회의',10,'CLOSED',14,'2026-12-08 12:16:06.179000','2026-12-08 12:16:06.445000',NULL,'2026-12-08 12:16:06.445000','DECIDED'),(5,'33BV1T8RN565ZGPP',1,'MT 마지막 날',13,'CLOSED',14,'2026-12-08 12:16:06.480000','2026-12-08 12:16:06.739000',NULL,'2026-12-08 12:16:06.739000','DECIDED');
/*!40000 ALTER TABLE `battle_room` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `flyway_schema_history`
--

DROP TABLE IF EXISTS `flyway_schema_history`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `flyway_schema_history` (
  `installed_rank` int NOT NULL,
  `version` varchar(50) DEFAULT NULL,
  `description` varchar(200) NOT NULL,
  `type` varchar(20) NOT NULL,
  `script` varchar(1000) NOT NULL,
  `checksum` int DEFAULT NULL,
  `installed_by` varchar(100) NOT NULL,
  `installed_on` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `execution_time` int NOT NULL,
  `success` tinyint(1) NOT NULL,
  PRIMARY KEY (`installed_rank`),
  KEY `flyway_schema_history_s_idx` (`success`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `flyway_schema_history`
--

LOCK TABLES `flyway_schema_history` WRITE;
/*!40000 ALTER TABLE `flyway_schema_history` DISABLE KEYS */;
INSERT INTO `flyway_schema_history` VALUES (1,'1','init schema','SQL','V1__init_schema.sql',2027456705,'menu_app','2026-12-08 12:15:58',261,1),(2,'2','seed default menus','SQL','V2__seed_default_menus.sql',1605989982,'menu_app','2026-12-08 12:15:58',8,1);
/*!40000 ALTER TABLE `flyway_schema_history` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `game_player`
--

DROP TABLE IF EXISTS `game_player`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `game_player` (
  `room_id` bigint NOT NULL,
  `participant_id` bigint NOT NULL,
  `room_menu_id` bigint NOT NULL,
  `selected_at` datetime(6) NOT NULL,
  `ready_at` datetime(6) DEFAULT NULL,
  `counted_slot` tinyint(1) NOT NULL DEFAULT '0',
  `elapsed_ms` int DEFAULT NULL,
  `recorded_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`room_id`,`participant_id`),
  KEY `room_id` (`room_id`,`room_menu_id`),
  CONSTRAINT `game_player_ibfk_1` FOREIGN KEY (`room_id`) REFERENCES `room_game` (`room_id`),
  CONSTRAINT `game_player_ibfk_2` FOREIGN KEY (`room_id`, `participant_id`) REFERENCES `participant` (`room_id`, `id`),
  CONSTRAINT `game_player_ibfk_3` FOREIGN KEY (`room_id`, `room_menu_id`) REFERENCES `room_menu` (`room_id`, `id`),
  CONSTRAINT `game_player_chk_1` CHECK ((`elapsed_ms` between 0 and 10000))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `game_player`
--

LOCK TABLES `game_player` WRITE;
/*!40000 ALTER TABLE `game_player` DISABLE KEYS */;
/*!40000 ALTER TABLE `game_player` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `group_member`
--

DROP TABLE IF EXISTS `group_member`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `group_member` (
  `group_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  `joined_at` datetime(6) NOT NULL,
  PRIMARY KEY (`group_id`,`user_id`),
  KEY `user_id` (`user_id`),
  CONSTRAINT `group_member_ibfk_1` FOREIGN KEY (`group_id`) REFERENCES `menu_group` (`id`),
  CONSTRAINT `group_member_ibfk_2` FOREIGN KEY (`user_id`) REFERENCES `app_user` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `group_member`
--

LOCK TABLES `group_member` WRITE;
/*!40000 ALTER TABLE `group_member` DISABLE KEYS */;
INSERT INTO `group_member` VALUES (1,1,'2026-12-08 12:16:03.997000'),(1,2,'2026-12-08 12:16:04.168000'),(1,3,'2026-12-08 12:16:04.181000');
/*!40000 ALTER TABLE `group_member` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `group_menu`
--

DROP TABLE IF EXISTS `group_menu`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `group_menu` (
  `group_id` bigint NOT NULL,
  `position` smallint NOT NULL,
  `menu_id` bigint NOT NULL,
  PRIMARY KEY (`group_id`,`position`),
  UNIQUE KEY `group_id` (`group_id`,`menu_id`),
  KEY `menu_id` (`menu_id`),
  CONSTRAINT `group_menu_ibfk_1` FOREIGN KEY (`group_id`) REFERENCES `menu_group` (`id`),
  CONSTRAINT `group_menu_ibfk_2` FOREIGN KEY (`menu_id`) REFERENCES `menu` (`id`),
  CONSTRAINT `group_menu_chk_1` CHECK ((`position` between 1 and 20))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `group_menu`
--

LOCK TABLES `group_menu` WRITE;
/*!40000 ALTER TABLE `group_menu` DISABLE KEYS */;
INSERT INTO `group_menu` VALUES (1,1,1),(1,2,2),(1,3,3),(1,4,4),(1,5,5),(1,6,6),(1,7,7),(1,8,8),(1,9,9),(1,10,10),(1,11,11),(1,12,12),(1,13,13),(1,14,14),(1,15,15),(1,16,16),(1,17,17),(1,18,18),(1,19,19),(1,20,20);
/*!40000 ALTER TABLE `group_menu` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `guest_identity`
--

DROP TABLE IF EXISTS `guest_identity`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `guest_identity` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `token_hash` binary(32) NOT NULL,
  `expires_at` datetime(6) NOT NULL,
  `claimed_by` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `token_hash` (`token_hash`),
  KEY `claimed_by` (`claimed_by`),
  CONSTRAINT `guest_identity_ibfk_1` FOREIGN KEY (`claimed_by`) REFERENCES `app_user` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `guest_identity`
--

LOCK TABLES `guest_identity` WRITE;
/*!40000 ALTER TABLE `guest_identity` DISABLE KEYS */;
/*!40000 ALTER TABLE `guest_identity` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `menu`
--

DROP TABLE IF EXISTS `menu`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `menu` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `canonical_key` varchar(120) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
  `name` varchar(60) NOT NULL,
  `name_en` varchar(100) DEFAULT NULL,
  `category` varchar(20) NOT NULL,
  `allergen_status` varchar(10) NOT NULL DEFAULT 'UNKNOWN',
  `allergen_tags` json NOT NULL,
  `source_ref` varchar(255) NOT NULL,
  `default_position` smallint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `canonical_key` (`canonical_key`),
  UNIQUE KEY `default_position` (`default_position`)
) ENGINE=InnoDB AUTO_INCREMENT=727 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `menu`
--

LOCK TABLES `menu` WRITE;
/*!40000 ALTER TABLE `menu` DISABLE KEYS */;
INSERT INTO `menu` VALUES (1,'떡볶이','떡볶이','Tteokbokki','KOREAN','UNKNOWN','[]','default:1',1),(2,'김밥','김밥','Gimbap','KOREAN','UNKNOWN','[]','default:2',2),(3,'김치찌개','김치찌개','Kimchi Stew','KOREAN','UNKNOWN','[]','default:3',3),(4,'삼겹살','삼겹살','Grilled Pork Belly','KOREAN','UNKNOWN','[]','default:4',4),(5,'국밥','국밥','Gukbap','KOREAN','UNKNOWN','[]','default:5',5),(6,'비빔밥','비빔밥','Bibimbap','KOREAN','UNKNOWN','[]','default:6',6),(7,'닭갈비','닭갈비','Dakgalbi','KOREAN','UNKNOWN','[]','default:7',7),(8,'짜장면','짜장면','Jajangmyeon','CHINESE','UNKNOWN','[]','default:8',8),(9,'짬뽕','짬뽕','Jjamppong','CHINESE','UNKNOWN','[]','default:9',9),(10,'마라탕','마라탕','Malatang','CHINESE','UNKNOWN','[]','default:10',10),(11,'초밥','초밥','Sushi','JAPANESE','UNKNOWN','[]','default:11',11),(12,'라멘','라멘','Ramen','JAPANESE','UNKNOWN','[]','default:12',12),(13,'돈가스','돈가스','Pork Cutlet','JAPANESE','UNKNOWN','[]','default:13',13),(14,'피자','피자','Pizza','WESTERN','UNKNOWN','[]','default:14',14),(15,'파스타','파스타','Pasta','WESTERN','UNKNOWN','[]','default:15',15),(16,'햄버거','햄버거','Burger','WESTERN','UNKNOWN','[]','default:16',16),(17,'치킨','치킨','Fried Chicken','OTHER','UNKNOWN','[]','default:17',17),(18,'쌀국수','쌀국수','Pho','OTHER','UNKNOWN','[]','default:18',18),(19,'샤브샤브','샤브샤브','Shabu-shabu','OTHER','UNKNOWN','[]','default:19',19),(20,'샐러드','샐러드','Salad','OTHER','UNKNOWN','[]','default:20',20),(21,'가오리찜','가오리찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D107-304000000-0001',NULL),(22,'가오리콩나물찜','가오리콩나물찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D407-305000000-0001',NULL),(23,'가자미구이','가자미구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D108-352000000-0001',NULL),(24,'가자미매운탕','가자미 매운탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-304000000-0001',NULL),(25,'가자미조림','가자미조림',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D311-506000000-0001',NULL),(26,'가자미찜','가자미찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D407-352000000-0001',NULL),(27,'가자미튀김','가자미튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D412-573000000-0001',NULL),(28,'가지전','가지전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D109-407000000-0001',NULL),(29,'가지찜','가지찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D407-353000000-0001',NULL),(30,'가지탕수','가지탕수',NULL,'CHINESE','UNKNOWN','[]','mfds-nutri-std:D412-574000000-0001',NULL),(31,'간짜장','간짜장',NULL,'CHINESE','UNKNOWN','[]','mfds-nutri-std:D103-141000000-0001',NULL),(32,'갈매기살구이','갈매기살구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D308-353050000-0001',NULL),(33,'갈비구이','갈비구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D108-354120000-0001',NULL),(34,'갈비찜','갈비찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D107-306130000-0001',NULL),(35,'갈비탕','갈비탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D105-199000000-0001',NULL),(36,'갈치구이','갈치구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D108-355030000-0001',NULL),(37,'갈치조림','갈치조림',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D411-507060000-0001',NULL),(38,'갈치찌개','갈치찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D106-259000000-0001',NULL),(39,'갈치튀김','갈치튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D412-575000000-0001',NULL),(40,'감바스','감바스',NULL,'WESTERN','UNKNOWN','[]','mfds-nutri-std:D310-449000000-0001',NULL),(41,'감자구이','감자구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-356000000-0001',NULL),(42,'감자국','감자국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D105-200000000-0001',NULL),(43,'감자그라탕','감자그라탕',NULL,'WESTERN','UNKNOWN','[]','mfds-nutri-std:D208-407000000-0001',NULL),(44,'감자된장국','감자 된장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-261000000-0001',NULL),(45,'감자밥','감자밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D701-053000000-0001',NULL),(46,'감자범벅','감자범벅',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D424-757000000-0001',NULL),(47,'감자샐러드','감자샐러드',NULL,'OTHER','UNKNOWN','[]','mfds-nutri-std:D414-664000000-0001',NULL),(48,'감자샐러드샌드위치','감자샐러드 샌드위치',NULL,'WESTERN','UNKNOWN','[]','mfds-nutri-std:D402-143000000-0001',NULL),(49,'감자소고기찌개','감자 소고기찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-305000000-0001',NULL),(50,'감자스프','감자스프',NULL,'WESTERN','UNKNOWN','[]','mfds-nutri-std:D504-199000000-0001',NULL),(51,'감자연근튀김','감자연근튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D712-576000000-0001',NULL),(52,'감자전','감자전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D109-408000000-0001',NULL),(53,'감자탕','감자탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D106-260000000-0001',NULL),(54,'감자튀김','감자튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D112-537000000-0001',NULL),(55,'감자호박된장국','감자 호박된장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D705-262000000-0001',NULL),(56,'개고기수육','개고기 수육',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D407-354000000-0001',NULL),(57,'개고기전골','개고기전골',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-261000000-0001',NULL),(58,'건갈치조림','건갈치조림',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D411-537000000-0001',NULL),(59,'건꼴뚜기조림','건꼴뚜기조림',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D411-538160000-0001',NULL),(60,'건새우미역국','건새우 미역국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-263000000-0001',NULL),(61,'게맛살튀김','게맛살튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D412-577000000-0001',NULL),(62,'게살죽','게살죽',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D304-179000000-0001',NULL),(63,'게장','게장',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D316-686010000-0001',NULL),(64,'게조림','게조림',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D411-539000000-0001',NULL),(65,'계란덮밥','계란덮밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D301-001000000-0001',NULL),(66,'고구마깻잎튀김','고구마깻잎튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D412-578000000-0001',NULL),(67,'고구마밥','고구마밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D501-056000000-0001',NULL),(68,'고구마전','고구마전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D109-409000000-0001',NULL),(69,'고구마튀김','고구마튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D312-539000000-0001',NULL),(70,'고기만두','고기만두',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D403-179000000-0001',NULL),(71,'고등어구이','고등어구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D108-357110000-0001',NULL),(72,'고등어조림','고등어조림',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D111-509000000-0001',NULL),(73,'고등어찌개','고등어찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D306-262000000-0001',NULL),(74,'고등어찜','고등어찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D407-355000000-0001',NULL),(75,'고등어튀김','고등어튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D412-579000000-0001',NULL),(76,'고디국','고디국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-264000000-0001',NULL),(77,'고추잡채','고추잡채',NULL,'CHINESE','UNKNOWN','[]','mfds-nutri-std:D310-453000000-0001',NULL),(78,'고추장찌개','고추장찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-263110000-0001',NULL),(79,'고추전','고추전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D309-410000000-0001',NULL),(80,'고추튀김','고추튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D312-540000000-0001',NULL),(81,'곤드레나물밥','곤드레나물밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D301-002000000-0001',NULL),(82,'곤드레밥','곤드레밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D401-003000000-0001',NULL),(83,'곰치국','곰치국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D305-202000000-0001',NULL),(84,'곰탕','곰탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D105-203000000-0001',NULL),(85,'곱창구이','곱창구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D108-359120000-0001',NULL),(86,'곱창볶음','곱창볶음',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D110-455160000-0001',NULL),(87,'곱창전골','곱창전골',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D306-264000000-0001',NULL),(88,'과일샐러드','과일샐러드',NULL,'OTHER','UNKNOWN','[]','mfds-nutri-std:D414-608000000-0001',NULL),(89,'광어매운탕','광어 매운탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-306000000-0001',NULL),(90,'국수','국수',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D103-142160000-0001',NULL),(91,'국수전골','국수전골',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-307000000-0001',NULL),(92,'군만두','군만두',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D403-180000000-0001',NULL),(93,'굴국','굴국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D105-204150000-0001',NULL),(94,'굴국밥','굴 국밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D401-057000000-0001',NULL),(95,'굴두부찌개','굴 두부찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D506-308000000-0001',NULL),(96,'굴미역국','굴 미역국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D505-265000000-0001',NULL),(97,'굴밥','굴밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D401-058000000-0001',NULL),(98,'굴비구이','굴비구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-360000000-0001',NULL),(99,'굴전','굴전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D309-411000000-0001',NULL),(100,'굴죽','굴죽',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D404-200000000-0001',NULL),(101,'굴찜','굴찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D407-356000000-0001',NULL),(102,'귀리밥','귀리밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D301-005000000-0001',NULL),(103,'그라탕','그라탕',NULL,'WESTERN','UNKNOWN','[]','mfds-nutri-std:D208-447000000-0001',NULL),(104,'근대된장국','근대 된장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-266000000-0001',NULL),(105,'기스면','기스면',NULL,'CHINESE','UNKNOWN','[]','mfds-nutri-std:D303-143000000-0001',NULL),(106,'김국','김국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-267000000-0001',NULL),(107,'김말이튀김','김말이튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D312-541000000-0001',NULL),(108,'김치고기만두','김치 고기만두',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D503-181000000-0001',NULL),(109,'김치국','김치국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D105-205000000-0001',NULL),(110,'김치돼지고기볶음','김치 돼지고기볶음',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D410-506000000-0001',NULL),(111,'김치된장국','김치 된장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-268000000-0001',NULL),(112,'김치만두','김치만두',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D403-182000000-0001',NULL),(113,'김치볶음밥','김치 볶음밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D201-059200000-0001',NULL),(114,'김치순두부','김치순두부',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-310000000-0001',NULL),(115,'김치전','김치전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D109-412000000-0001',NULL),(116,'김치전골','김치전골',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D106-265000000-0001',NULL),(117,'김치찜','김치찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D307-309000000-0001',NULL),(118,'김치청국장찌개','김치 청국장찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D606-309000000-0001',NULL),(119,'김치콩나물국','김치 콩나물국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-269000000-0001',NULL),(120,'깐쇼새우','깐쇼새우',NULL,'CHINESE','UNKNOWN','[]','mfds-nutri-std:D412-543000000-0001',NULL),(121,'깐풍기','깐풍기',NULL,'CHINESE','UNKNOWN','[]','mfds-nutri-std:D412-581000000-0001',NULL),(122,'깐풍새우','깐풍새우',NULL,'CHINESE','UNKNOWN','[]','mfds-nutri-std:D312-545000000-0001',NULL),(123,'깨죽','깨죽',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D304-180000000-0001',NULL),(124,'깻잎전','깻잎전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D309-413000000-0001',NULL),(125,'깻잎튀김','깻잎튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D412-582000000-0001',NULL),(126,'꼬리곰탕','꼬리곰탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-270000000-0001',NULL),(127,'꼬막찜','꼬막찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D107-312000000-0001',NULL),(128,'꼬치구이','꼬치구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D108-362041400-0001',NULL),(129,'꽁치구이','꽁치구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-363000000-0001',NULL),(130,'꽁치조림','꽁치조림',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D111-511000000-0001',NULL),(131,'꽁치찌개','꽁치찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D306-267000000-0001',NULL),(132,'꽁치튀김','꽁치튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D412-583000000-0001',NULL),(133,'꽃게매운탕','꽃게 매운탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-311000000-0001',NULL),(134,'꽃게장','꽃게장',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D116-693010000-0001',NULL),(135,'꽃게찜','꽃게찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D407-357000000-0001',NULL),(136,'꽃게콩나물찜','꽃게콩나물찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D407-313000000-0001',NULL),(137,'꽃게탕','꽃게탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D106-268000000-0001',NULL),(138,'꽈리고추오징어조림','꽈리고추 오징어조림',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D511-542000000-0001',NULL),(139,'꽈리고추찜','꽈리고추찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D107-314000000-0001',NULL),(140,'꿩불고기','꿩불고기',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D308-364000000-0001',NULL),(141,'나베','나베',NULL,'JAPANESE','UNKNOWN','[]','mfds-nutri-std:D306-269000000-0001',NULL),(142,'나폴리탄스파게티','나폴리탄 스파게티',NULL,'WESTERN','UNKNOWN','[]','mfds-nutri-std:D703-183000000-0001',NULL),(143,'낙지덮밥','낙지 덮밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D401-060000000-0001',NULL),(144,'낙지볶음','낙지볶음',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D110-457000000-0001',NULL),(145,'낙지비빔밥','낙지 비빔밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D401-061000000-0001',NULL),(146,'낙지삼겹살볶음','낙지 삼겹살 볶음',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D410-509000000-0001',NULL),(147,'낙지전골','낙지전골',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D106-270000000-0001',NULL),(148,'낙지찜','낙지찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D407-315000000-0001',NULL),(149,'낙지탕','낙지탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D305-207000000-0001',NULL),(150,'난자완스','난자완스',NULL,'CHINESE','UNKNOWN','[]','mfds-nutri-std:D312-584000000-0001',NULL),(151,'내장전골','내장전골',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-271000000-0001',NULL),(152,'내장탕','내장탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D105-208000000-0001',NULL),(153,'냉면','냉면',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D103-144180000-0001',NULL),(154,'냉이된장국','냉이 된장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-273000000-0001',NULL),(155,'냉채','냉채',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D114-612090000-0001',NULL),(156,'넙치구이','넙치구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-408000000-0001',NULL),(157,'녹두빈대떡','녹두빈대떡',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D309-415000000-0001',NULL),(158,'녹두전','녹두전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D409-448000000-0001',NULL),(159,'느타리버섯구이','느타리버섯 구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-409000000-0001',NULL),(160,'느타리버섯튀김','느타리버섯튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D412-585000000-0001',NULL),(161,'다슬기된장국','다슬기 된장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-274000000-0001',NULL),(162,'단호박샐러드','단호박 샐러드',NULL,'OTHER','UNKNOWN','[]','mfds-nutri-std:D414-667000000-0001',NULL),(163,'단호박찜','단호박찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D407-316000000-0001',NULL),(164,'달걀국','달걀국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D105-210000000-0001',NULL),(165,'달걀샐러드','달걀 샐러드',NULL,'OTHER','UNKNOWN','[]','mfds-nutri-std:D414-668000000-0001',NULL),(166,'달걀탕','달걀탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D105-211260000-0001',NULL),(167,'달걀튀김','달걀튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D412-586000000-0001',NULL),(168,'달래된장국','달래 된장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D505-275000000-0001',NULL),(169,'닭가슴살샐러드','닭가슴살 샐러드',NULL,'OTHER','UNKNOWN','[]','mfds-nutri-std:D414-669110000-0001',NULL),(170,'닭강정','닭강정',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D412-587000000-0001',NULL),(171,'닭고기냉채','닭고기냉채',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D414-671000000-0001',NULL),(172,'닭고기덮밥','닭고기 덮밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D401-062000000-0001',NULL),(173,'닭고기미역국','닭고기 미역국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-276000000-0001',NULL),(174,'닭고기샐러드','닭고기 샐러드',NULL,'OTHER','UNKNOWN','[]','mfds-nutri-std:D514-670000000-0001',NULL),(175,'닭고기육개장','닭고기육개장',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-212000000-0001',NULL),(176,'닭고기탕수','닭고기 탕수',NULL,'CHINESE','UNKNOWN','[]','mfds-nutri-std:D412-588000000-0001',NULL),(177,'닭곰탕','닭곰탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D105-213000000-0001',NULL),(178,'닭구이','닭구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D108-365000000-0001',NULL),(179,'닭껍데기튀김','닭껍데기튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D212-567000000-0001',NULL),(180,'닭꼬치구이','닭꼬치구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-410000000-0001',NULL),(181,'닭날개구이','닭날개구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-366000000-0001',NULL),(182,'닭다리구이','닭다리구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D208-367000000-0001',NULL),(183,'닭다리조림','닭다리조림',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D511-546000000-0001',NULL),(184,'닭다리튀김','닭다리튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D112-547010000-0001',NULL),(185,'닭도리탕','닭도리탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D411-513000000-0001',NULL),(186,'닭모래집볶음','닭모래집볶음',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D310-460000000-0001',NULL),(187,'닭모래집튀김','닭모래집튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D212-548000000-0001',NULL),(188,'닭발구이','닭발구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D108-368000000-0001',NULL),(189,'닭발볶음','닭발볶음',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D110-461000000-0001',NULL),(190,'닭발튀김','닭발튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D212-568000000-0001',NULL),(191,'닭백숙','닭백숙',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-214000000-0001',NULL),(192,'닭볶음','닭볶음',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D410-510000000-0001',NULL),(193,'닭볶음탕','닭볶음탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D111-514000000-0001',NULL),(194,'닭조림','닭조림',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D111-515000000-0001',NULL),(195,'닭죽','닭죽',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D104-181000000-0001',NULL),(196,'닭찜','닭찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D107-318000000-0001',NULL),(197,'닭튀김샐러드','닭튀김 샐러드',NULL,'OTHER','UNKNOWN','[]','mfds-nutri-std:D414-672000000-0001',NULL),(198,'대구매운탕','대구 매운탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-312000000-0001',NULL),(199,'대구볼찜','대구볼찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D407-319000000-0001',NULL),(200,'대구지리','대구지리',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-313000000-0001',NULL),(201,'대구찜','대구찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D307-320000000-0001',NULL),(202,'대구탕','대구탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-314000000-0001',NULL),(203,'대구튀김','대구튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D412-589000000-0001',NULL),(204,'대창구이','대창구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D308-370120000-0001',NULL),(205,'대합미역국','대합 미역국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D505-277000000-0001',NULL),(206,'대합죽','대합죽',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D404-201000000-0001',NULL),(207,'더덕구이','더덕구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D308-371000000-0001',NULL),(208,'덮밥','덮밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D101-010080000-0001',NULL),(209,'도가니탕','도가니탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D105-215000000-0001',NULL),(210,'도다리구이','도다리구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-411000000-0001',NULL),(211,'도라지튀김','도라지튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D412-590000000-0001',NULL),(212,'도루묵조림','도루묵조림',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D411-547000000-0001',NULL),(213,'도루묵찌개','도루묵찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-315000000-0001',NULL),(214,'도미매운탕','도미 매운탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-316000000-0001',NULL),(215,'도미찜','도미찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D407-358000000-0001',NULL),(216,'도미튀김','도미튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D412-591000000-0001',NULL),(217,'돌솥비빔밥','돌솥 비빔밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D401-011000000-0001',NULL),(218,'동태국','동태국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D105-272000000-0001',NULL),(219,'동태까스','동태까스',NULL,'JAPANESE','UNKNOWN','[]','mfds-nutri-std:D512-551130000-0001',NULL),(220,'동태매운탕','동태 매운탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D606-317000000-0001',NULL),(221,'동태양념구이','동태양념구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-412000000-0001',NULL),(222,'동태전','동태전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D309-418000000-0001',NULL),(223,'동태조림','동태조림',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D311-516000000-0001',NULL),(224,'동태찌개','동태찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D106-273000000-0001',NULL),(225,'동태찜','동태찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D307-322000000-0001',NULL),(226,'동태튀김','동태튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D412-592000000-0001',NULL),(227,'동파육','동파육',NULL,'CHINESE','UNKNOWN','[]','mfds-nutri-std:D307-323000000-0001',NULL),(228,'돼지갈비강정','돼지갈비강정',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D412-593000000-0001',NULL),(229,'돼지갈비구이','돼지갈비구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D208-373000000-0001',NULL),(230,'돼지갈비전골','돼지갈비전골',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D606-318000000-0001',NULL),(231,'돼지갈비찜','돼지갈비찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D107-324000000-0001',NULL),(232,'돼지고기강정','돼지고기강정',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D412-594000000-0001',NULL),(233,'돼지고기꼬치구이','돼지고기 꼬치구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-413000000-0001',NULL),(234,'돼지고기덮밥','돼지고기덮밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D601-012000000-0001',NULL),(235,'돼지고기볶음','돼지고기볶음',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D110-464110000-0001',NULL),(236,'돼지고기스테이크','돼지고기 스테이크',NULL,'WESTERN','UNKNOWN','[]','mfds-nutri-std:D408-414000000-0001',NULL),(237,'돼지고기찌개','돼지고기찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D106-274000000-0001',NULL),(238,'돼지고기찜','돼지고기찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D607-326000000-0001',NULL),(239,'돼지고기튀김','돼지고기튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D412-595000000-0001',NULL),(240,'돼지껍데기구이','돼지껍데기구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D308-374000000-0001',NULL),(241,'돼지등갈비찜','돼지등갈비찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D307-327000000-0001',NULL),(242,'돼지머리국밥','돼지머리국밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D401-063000000-0001',NULL),(243,'돼지불고기','돼지불고기',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D308-375000000-0001',NULL),(244,'돼지사태찜','돼지사태찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D407-359000000-0001',NULL),(245,'된장국','된장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D105-216010000-0001',NULL),(246,'된장찌개','된장찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D106-275000000-0001',NULL),(247,'두부국','두부국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-280000000-0001',NULL),(248,'두부달걀찜','두부 달걀찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D407-360000000-0001',NULL),(249,'두부달걀탕','두부 달걀탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-278000000-0001',NULL),(250,'두부된장국','두부 된장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-279000000-0001',NULL),(251,'두부명란찌개','두부 명란찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D506-319000000-0001',NULL),(252,'두부애호박찌개','두부 애호박찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D506-320000000-0001',NULL),(253,'두부전','두부전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D309-420000000-0001',NULL),(254,'두부전골','두부전골',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D306-276000000-0001',NULL),(255,'두부조림','두부조림',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D111-517000000-0001',NULL),(256,'두부찌개','두부찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D106-277010000-0001',NULL),(257,'두부청국장찌개','두부 청국장찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-321000000-0001',NULL),(258,'두부탕수','두부 탕수',NULL,'CHINESE','UNKNOWN','[]','mfds-nutri-std:D412-596000000-0001',NULL),(259,'두부튀김','두부튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D412-597000000-0001',NULL),(260,'들깨국','들깨국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D505-217000000-0001',NULL),(261,'들깨죽','들깨죽',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D504-202000000-0001',NULL),(262,'등심돈가스','등심돈가스',NULL,'JAPANESE','UNKNOWN','[]','mfds-nutri-std:D412-598000000-0001',NULL),(263,'땅콩죽','땅콩죽',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D404-203000000-0001',NULL),(264,'떡갈비','떡갈비',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D108-376000000-0001',NULL),(265,'떡국','떡국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D103-145000000-0001',NULL),(266,'떡만두국','떡만두국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D103-146000000-0001',NULL),(267,'떡산적','떡산적',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D409-450060000-0001',NULL),(268,'라면','라면',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D103-148000000-0001',NULL),(269,'라볶이','라볶이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D110-468000000-0001',NULL),(270,'라조기','라조기',NULL,'CHINESE','UNKNOWN','[]','mfds-nutri-std:D312-553000000-0001',NULL),(271,'런천미트구이','런천미트구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D108-377000000-0001',NULL),(272,'리조또','리조또',NULL,'WESTERN','UNKNOWN','[]','mfds-nutri-std:D201-013000000-0001',NULL),(273,'마카로니샐러드','마카로니 샐러드',NULL,'OTHER','UNKNOWN','[]','mfds-nutri-std:D414-676000000-0001',NULL),(274,'마파두부','마파두부',NULL,'CHINESE','UNKNOWN','[]','mfds-nutri-std:D110-470000000-0001',NULL),(275,'막국수','막국수',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D403-184000000-0001',NULL),(276,'막창구이','막창구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D308-378120000-0001',NULL),(277,'만두','만두',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D103-150010000-0001',NULL),(278,'만두국','만두국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D103-151300000-0001',NULL),(279,'만두전골','만두전골',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D306-279000000-0001',NULL),(280,'만두탕수','만두탕수',NULL,'CHINESE','UNKNOWN','[]','mfds-nutri-std:D403-185000000-0001',NULL),(281,'맛살전','맛살전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D109-421000000-0001',NULL),(282,'망둥어찌개','망둥어찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-322000000-0001',NULL),(283,'망둥어찜','망둥어찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D707-361000000-0001',NULL),(284,'매생이국','매생이국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D305-218000000-0001',NULL),(285,'매운탕','매운탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D106-280080000-0001',NULL),(286,'메기매운탕','메기 매운탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-323000000-0001',NULL),(287,'메기찜','메기찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D407-362000000-0001',NULL),(288,'메밀국수','메밀국수',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D103-152380000-0001',NULL),(289,'메밀묵국','메밀묵국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-282000000-0001',NULL),(290,'메밀소바','메밀소바',NULL,'JAPANESE','UNKNOWN','[]','mfds-nutri-std:D303-153000000-0001',NULL),(291,'메밀전','메밀전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D109-422000000-0001',NULL),(292,'멕시컨샐러드','멕시컨샐러드',NULL,'OTHER','UNKNOWN','[]','mfds-nutri-std:D414-678000000-0001',NULL),(293,'멘보샤','멘보샤',NULL,'CHINESE','UNKNOWN','[]','mfds-nutri-std:D212-554000000-0001',NULL),(294,'멸치미역국','멸치 미역국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D705-283000000-0001',NULL),(295,'명란찌개','명란찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D506-324000000-0001',NULL),(296,'명란찜','명란찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D407-363000000-0001',NULL),(297,'명태매운탕','명태 매운탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-325000000-0001',NULL),(298,'모듬김밥','모듬 김밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D401-064000000-0001',NULL),(299,'모듬채소전','모듬채소전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D409-451000000-0001',NULL),(300,'모듬채소전골','모듬채소전골',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-326000000-0001',NULL),(301,'모듬초밥','모듬 초밥',NULL,'JAPANESE','UNKNOWN','[]','mfds-nutri-std:D401-065000000-0001',NULL),(302,'모듬회','모듬회',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D427-763000000-0001',NULL),(303,'모밀국수','모밀국수',NULL,'JAPANESE','UNKNOWN','[]','mfds-nutri-std:D403-186000000-0001',NULL),(304,'몸국','몸국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-284000000-0001',NULL),(305,'무국','무국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D105-219240000-0001',NULL),(306,'무된장국','무 된장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-285000000-0001',NULL),(307,'무밥','무밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D401-066000000-0001',NULL),(308,'무북어국','무 북어국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-286000000-0001',NULL),(309,'묵국','묵국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D105-220140000-0001',NULL),(310,'묵말이','묵말이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D305-221110000-0001',NULL),(311,'묵밥','묵밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D301-015000000-0001',NULL),(312,'문어볶음','문어볶음',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D110-474090000-0001',NULL),(313,'물냉면','물냉면',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D403-187000000-0001',NULL),(314,'물만두','물만두',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D403-188000000-0001',NULL),(315,'물회','물회',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D114-630280000-0001',NULL),(316,'미꾸라지튀김','미꾸라지튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D312-555000000-0001',NULL),(317,'미나리전','미나리전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D309-423000000-0001',NULL),(318,'미더덕찜','미더덕찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D407-364000000-0001',NULL),(319,'미소된장국','미소된장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D305-222000000-0001',NULL),(320,'미역국','미역국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D105-223000000-0001',NULL),(321,'미역된장국','미역 된장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-287000000-0001',NULL),(322,'미트스파게티','미트 스파게티',NULL,'WESTERN','UNKNOWN','[]','mfds-nutri-std:D203-189000000-0001',NULL),(323,'민어구이','민어구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-415000000-0001',NULL),(324,'민어매운탕','민어 매운탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-327000000-0001',NULL),(325,'밀면','밀면',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D303-154200000-0001',NULL),(326,'밀푀유나베','밀푀유나베',NULL,'JAPANESE','UNKNOWN','[]','mfds-nutri-std:D306-281000000-0001',NULL),(327,'바지락국','바지락국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D505-290000000-0001',NULL),(328,'바지락된장국','바지락 된장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-288000000-0001',NULL),(329,'바지락미역국','바지락 미역국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-289000000-0001',NULL),(330,'바지락수제비','바지락 수제비',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D403-190520000-0001',NULL),(331,'바지락찜','바지락찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D407-365000000-0001',NULL),(332,'밤밥','밤밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D501-067000000-0001',NULL),(333,'배추국','배추국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D105-225240000-0001',NULL),(334,'배추된장국','배추 된장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-291000000-0001',NULL),(335,'배추전','배추전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D309-424000000-0001',NULL),(336,'백합죽','백합죽',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D304-183000000-0001',NULL),(337,'뱅어포구이','뱅어포구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D108-379000000-0001',NULL),(338,'뱅어포튀김','뱅어포튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D512-599000000-0001',NULL),(339,'버섯구이','버섯구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D108-380000000-0001',NULL),(340,'버섯국','버섯국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D705-293000000-0001',NULL),(341,'버섯덮밥','버섯 덮밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D401-068000000-0001',NULL),(342,'버섯매운탕','버섯 매운탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D606-328000000-0001',NULL),(343,'버섯샤브샤브','버섯 샤브샤브',NULL,'OTHER','UNKNOWN','[]','mfds-nutri-std:D406-329000000-0001',NULL),(344,'버섯전','버섯전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D109-425100000-0001',NULL),(345,'버섯전골','버섯전골',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D106-282000000-0001',NULL),(346,'버섯조림','버섯조림',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D111-522000000-0001',NULL),(347,'버섯찌개','버섯찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D306-283000000-0001',NULL),(348,'번데기탕','번데기탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-330000000-0001',NULL),(349,'베이컨떡말이구이','베이컨떡말이구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-416000000-0001',NULL),(350,'병어구이','병어구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-417000000-0001',NULL),(351,'병어조림','병어조림',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D111-523000000-0001',NULL),(352,'병어찌개','병어찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-331000000-0001',NULL),(353,'보신탕','보신탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-332000000-0001',NULL),(354,'복매운탕','복 매운탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-333000000-0001',NULL),(355,'복어튀김','복어튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D312-557000000-0001',NULL),(356,'복죽','복죽',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D404-204000000-0001',NULL),(357,'복지리','복지리',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-334000000-0001',NULL),(358,'복찜','복찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D407-329000000-0001',NULL),(359,'볶음밥','볶음밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D101-017000000-0001',NULL),(360,'볶음우동','볶음 우동',NULL,'JAPANESE','UNKNOWN','[]','mfds-nutri-std:D403-191000000-0001',NULL),(361,'볼락매운탕','볼락 매운탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-335000000-0001',NULL),(362,'부대찌개','부대찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D106-284000000-0001',NULL),(363,'부추전','부추전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D109-426000000-0001',NULL),(364,'북어강정','북어강정',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D312-558030000-0001',NULL),(365,'북어구이','북어구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D608-418000000-0001',NULL),(366,'북어국','북어국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D105-226000000-0001',NULL),(367,'북어양념구이','북어양념구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-419000000-0001',NULL),(368,'북어조림','북어조림',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D311-524000000-0001',NULL),(369,'북어찜','북어찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D307-330000000-0001',NULL),(370,'북어튀김','북어튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D212-569000000-0001',NULL),(371,'분짜','분짜',NULL,'OTHER','UNKNOWN','[]','mfds-nutri-std:D303-156000000-0001',NULL),(372,'불고기전골','불고기전골',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D306-285000000-0001',NULL),(373,'불낙전골','불낙전골',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D306-286000000-0001',NULL),(374,'붕어매운탕','붕어 매운탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-336000000-0001',NULL),(375,'붕어찜','붕어찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D307-331000000-0001',NULL),(376,'비빔국수','비빔국수',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D303-157000000-0001',NULL),(377,'비빔냉면','비빔냉면',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D403-192000000-0001',NULL),(378,'비빔막국수','비빔막국수',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D403-158000000-0001',NULL),(379,'비빔면','비빔면',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D303-159000000-0001',NULL),(380,'비빔잡곡밥','비빔 잡곡밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D401-069000000-0001',NULL),(381,'비프까스','비프까스',NULL,'JAPANESE','UNKNOWN','[]','mfds-nutri-std:D412-600000000-0001',NULL),(382,'뼈다귀해장국','뼈다귀해장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-294000000-0001',NULL),(383,'사골국','사골국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D105-227000000-0001',NULL),(384,'사태찜','사태찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D107-332130000-0001',NULL),(385,'산적','산적',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D109-427050000-0001',NULL),(386,'삼각김밥','삼각김밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D101-019460000-0001',NULL),(387,'삼겹살구이','삼겹살구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D108-382000000-0001',NULL),(388,'삼겹살볶음','삼겹살볶음',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D110-478220000-0001',NULL),(389,'삼계탕','삼계탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D105-228000000-0001',NULL),(390,'삼치구이','삼치구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D108-383000000-0001',NULL),(391,'삼치양념구이','삼치 양념구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D508-420000000-0001',NULL),(392,'삼치조림','삼치조림',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D111-525000000-0001',NULL),(393,'삼치찌개','삼치찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-337000000-0001',NULL),(394,'삼치카레구이','삼치 카레구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D508-421000000-0001',NULL),(395,'삼치튀김','삼치튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D612-601000000-0001',NULL),(396,'새송이버섯구이','새송이버섯 구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-422000000-0001',NULL),(397,'새송이버섯전','새송이버섯전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D409-428000000-0001',NULL),(398,'새싹샐러드','새싹 샐러드',NULL,'OTHER','UNKNOWN','[]','mfds-nutri-std:D414-692000000-0001',NULL),(399,'새우구이','새우구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D108-384000000-0001',NULL),(400,'새우볶음','새우볶음',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D110-480000000-0001',NULL),(401,'새우전','새우전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D309-429000000-0001',NULL),(402,'새우젓국','새우젓국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-296000000-0001',NULL),(403,'새우조림','새우조림',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D411-557000000-0001',NULL),(404,'새우탕','새우탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D105-229000000-0001',NULL),(405,'새우탕수','새우 탕수',NULL,'CHINESE','UNKNOWN','[]','mfds-nutri-std:D412-602000000-0001',NULL),(406,'새우튀김','새우튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D212-570000000-0001',NULL),(407,'새우튀김롤','새우튀김롤',NULL,'JAPANESE','UNKNOWN','[]','mfds-nutri-std:D301-020000000-0001',NULL),(408,'샌드위치','샌드위치',NULL,'WESTERN','UNKNOWN','[]','mfds-nutri-std:D102-096060000-0001',NULL),(409,'생선까스','생선까스',NULL,'JAPANESE','UNKNOWN','[]','mfds-nutri-std:D312-559000000-0001',NULL),(410,'생선전','생선전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D309-430010000-0001',NULL),(411,'서대구이','서대구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-423000000-0001',NULL),(412,'섞어찌개','섞어찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-338000000-0001',NULL),(413,'선지해장국','선지해장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-297470000-0001',NULL),(414,'선짓국','선짓국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-298000000-0001',NULL),(415,'설렁탕','설렁탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D105-231000000-0001',NULL),(416,'세발낙지볶음','세발낙지볶음',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D510-519000000-0001',NULL),(417,'세발낙지찜','세발낙지찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D407-366000000-0001',NULL),(418,'소간채소볶음','소간 채소볶음',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D410-520000000-0001',NULL),(419,'소갈비구이','소갈비 구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-424000000-0001',NULL),(420,'소갈비찜','소갈비찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D407-333000000-0001',NULL),(421,'소고기감자죽','소고기 감자죽',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D404-205000000-0001',NULL),(422,'소고기국','소고기국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-302156200-0001',NULL),(423,'소고기국밥','소고기 국밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D401-070000000-0001',NULL),(424,'소고기덮밥','소고기 덮밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D501-071000000-0001',NULL),(425,'소고기두부국','소고기 두부국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D705-299000000-0001',NULL),(426,'소고기떡찜','소고기 떡찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D507-367000000-0001',NULL),(427,'소고기무국','소고기 무국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D505-300000000-0001',NULL),(428,'소고기미역국','소고기 미역국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-301000000-0001',NULL),(429,'소고기버섯죽','소고기버섯죽',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D304-184000000-0001',NULL),(430,'소고기볶음','소고기볶음',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D110-481090000-0001',NULL),(431,'소고기산적','소고기산적',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D309-431000000-0001',NULL),(432,'소고기샌드위치','소고기 샌드위치',NULL,'WESTERN','UNKNOWN','[]','mfds-nutri-std:D402-144000000-0001',NULL),(433,'소고기샤브샤브','소고기샤브샤브',NULL,'OTHER','UNKNOWN','[]','mfds-nutri-std:D406-288000000-0001',NULL),(434,'소고기스튜','소고기스튜',NULL,'WESTERN','UNKNOWN','[]','mfds-nutri-std:D407-368000000-0001',NULL),(435,'소고기완자전','소고기 완자전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D409-452000000-0001',NULL),(436,'소고기육개장','소고기육개장',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D505-232000000-0001',NULL),(437,'소고기전골','소고기전골',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D106-289000000-0001',NULL),(438,'소고기찜','소고기찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D407-369000000-0001',NULL),(439,'소고기채소볶음','소고기채소볶음',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D410-521000000-0001',NULL),(440,'소고기튀김','소고기튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D412-603000000-0001',NULL),(441,'소곱창구이','소곱창 구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-425000000-0001',NULL),(442,'소곱창볶음','소곱창 볶음',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D410-522000000-0001',NULL),(443,'소내장구이','소내장구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-385000000-0001',NULL),(444,'소등심구이','소등심구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-427000000-0001',NULL),(445,'소등심스테이크','소등심 스테이크',NULL,'WESTERN','UNKNOWN','[]','mfds-nutri-std:D408-426000000-0001',NULL),(446,'소라산적','소라산적',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D309-432000000-0001',NULL),(447,'소불고기','소불고기',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D108-386000000-0001',NULL),(448,'소사태찜','소사태찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D507-370000000-0001',NULL),(449,'소시지튀김','소시지튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D412-604000000-0001',NULL),(450,'소안심스테이크','소안심스테이크',NULL,'WESTERN','UNKNOWN','[]','mfds-nutri-std:D408-428000000-0001',NULL),(451,'소탕','소탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D305-233000000-0001',NULL),(452,'송어매운탕','송어 매운탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-339000000-0001',NULL),(453,'수육','수육',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D107-335130000-0001',NULL),(454,'수제비','수제비',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D103-160000000-0001',NULL),(455,'순대','순대',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D107-337000000-0001',NULL),(456,'순대국','순대국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D105-234000000-0001',NULL),(457,'순대볶음','순대볶음',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D310-483000000-0001',NULL),(458,'순대전골','순대전골',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-290000000-0001',NULL),(459,'순두부찌개','순두부찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D106-291030000-0001',NULL),(460,'순현미밥','순 현미밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D501-072000000-0001',NULL),(461,'숭어매운탕','숭어 매운탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-340000000-0001',NULL),(462,'스크램블드에그','스크램블드에그',NULL,'WESTERN','UNKNOWN','[]','mfds-nutri-std:D109-433000000-0001',NULL),(463,'스테이크','스테이크',NULL,'WESTERN','UNKNOWN','[]','mfds-nutri-std:D108-387140000-0001',NULL),(464,'스파게티','스파게티',NULL,'WESTERN','UNKNOWN','[]','mfds-nutri-std:D103-161220000-0001',NULL),(465,'스프','스프',NULL,'WESTERN','UNKNOWN','[]','mfds-nutri-std:D104-185060000-0001',NULL),(466,'시금치된장국','시금치 된장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-303000000-0001',NULL),(467,'시래기된장국','시래기 된장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-304000000-0001',NULL),(468,'쑥된장국','쑥 된장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-305000000-0001',NULL),(469,'쑥전','쑥전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-429000000-0001',NULL),(470,'쑥튀김','쑥튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D412-606000000-0001',NULL),(471,'아구탕','아구탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D305-235000000-0001',NULL),(472,'아귀매운탕','아귀 매운탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-341000000-0001',NULL),(473,'아귀지리','아귀지리',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-292000000-0001',NULL),(474,'아귀찜','아귀찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D107-338000000-0001',NULL),(475,'아욱된장국','아욱 된장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-306000000-0001',NULL),(476,'알밥','알밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D101-023000000-0001',NULL),(477,'알탕','알탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D106-293000000-0001',NULL),(478,'애호박감자된장국','애호박 감자된장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D505-307170000-0001',NULL),(479,'애호박된장국','애호박 된장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D705-308000000-0001',NULL),(480,'애호박부침개','애호박부침개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D409-453160000-0001',NULL),(481,'애호박전','애호박전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D109-434000000-0001',NULL),(482,'애호박죽','애호박죽',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D504-206000000-0001',NULL),(483,'애호박찌개','애호박찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-342000000-0001',NULL),(484,'애호박찜','애호박찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D107-339000000-0001',NULL),(485,'양념돼지고기튀김','양념 돼지고기튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D412-607000000-0001',NULL),(486,'양미리조림','양미리조림',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D111-526000000-0001',NULL),(487,'양배추된장국','양배추 된장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D505-309000000-0001',NULL),(488,'양배추사과샐러드','양배추 사과 샐러드',NULL,'OTHER','UNKNOWN','[]','mfds-nutri-std:D514-700000000-0001',NULL),(489,'양배추샐러드','양배추 샐러드',NULL,'OTHER','UNKNOWN','[]','mfds-nutri-std:D414-701000000-0001',NULL),(490,'양배추오이샐러드','양배추오이 샐러드',NULL,'OTHER','UNKNOWN','[]','mfds-nutri-std:D514-703000000-0001',NULL),(491,'양상추샐러드','양상추 샐러드',NULL,'OTHER','UNKNOWN','[]','mfds-nutri-std:D414-704000000-0001',NULL),(492,'양송이덮밥','양송이 덮밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D401-073000000-0001',NULL),(493,'양장피','양장피',NULL,'CHINESE','UNKNOWN','[]','mfds-nutri-std:D114-642000000-0001',NULL),(494,'양태구이','양태구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-430000000-0001',NULL),(495,'양파링튀김','양파링튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D312-560000000-0001',NULL),(496,'양파소고기전','양파 소고기전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D409-454000000-0001',NULL),(497,'어묵국','어묵국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-310000000-0001',NULL),(498,'어묵매운탕','어묵 매운탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-343000000-0001',NULL),(499,'어묵우동','어묵 우동',NULL,'JAPANESE','UNKNOWN','[]','mfds-nutri-std:D403-193000000-0001',NULL),(500,'어묵전','어묵전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D409-455000000-0001',NULL),(501,'어묵탕','어묵탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D105-237000000-0001',NULL),(502,'어묵튀김','어묵튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D412-608000000-0001',NULL),(503,'어육소시지전','어육소시지전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D409-435000000-0001',NULL),(504,'어죽','어죽',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D304-187000000-0001',NULL),(505,'어탕','어탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D305-239000000-0001',NULL),(506,'얼갈이된장국','얼갈이 된장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-313000000-0001',NULL),(507,'연근전','연근전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D509-456000000-0001',NULL),(508,'연근튀김','연근튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D412-609000000-0001',NULL),(509,'연두부찌개','연두부찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-344000000-0001',NULL),(510,'연두부찜','연두부찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D407-371000000-0001',NULL),(511,'연어구이','연어구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D308-388000000-0001',NULL),(512,'연어롤','연어롤',NULL,'JAPANESE','UNKNOWN','[]','mfds-nutri-std:D301-024000000-0001',NULL),(513,'연어튀김','연어튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D512-610000000-0001',NULL),(514,'연잎밥','연잎밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D301-025000000-0001',NULL),(515,'연포탕','연포탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D305-240000000-0001',NULL),(516,'열무된장국','열무 된장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D505-314000000-0001',NULL),(517,'열무비빔밥','열무 비빔밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D401-074000000-0001',NULL),(518,'영양돌솥밥','영양돌솥밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D101-026000000-0001',NULL),(519,'오겹살구이','오겹살구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D308-389050000-0001',NULL),(520,'오리간장불고기','오리 간장불고기',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D708-431000000-0001',NULL),(521,'오리감자죽','오리감자죽',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D404-207000000-0001',NULL),(522,'오리고기구이','오리고기구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D108-390000000-0001',NULL),(523,'오리백숙','오리백숙',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D106-294000000-0001',NULL),(524,'오리볶음','오리볶음',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D410-487000000-0001',NULL),(525,'오리불고기','오리불고기',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D108-392000000-0001',NULL),(526,'오리죽','오리죽',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D104-188000000-0001',NULL),(527,'오리탕','오리탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D106-295000000-0001',NULL),(528,'오므라이스','오므라이스',NULL,'WESTERN','UNKNOWN','[]','mfds-nutri-std:D101-028000000-0001',NULL),(529,'오믈렛','오믈렛',NULL,'WESTERN','UNKNOWN','[]','mfds-nutri-std:D409-457000000-0001',NULL),(530,'오븐스파게티','오븐스파게티',NULL,'WESTERN','UNKNOWN','[]','mfds-nutri-std:D203-194000000-0001',NULL),(531,'오징어국','오징어국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D105-242000000-0001',NULL),(532,'오징어덮밥','오징어 덮밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D401-075480000-0001',NULL),(533,'오징어볶음','오징어볶음',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D110-488000000-0001',NULL),(534,'오징어불고기','오징어불고기',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-432000000-0001',NULL),(535,'오징어산적','오징어산적',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D309-436000000-0001',NULL),(536,'오징어순대','오징어순대',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D307-340000000-0001',NULL),(537,'오징어조림','오징어조림',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D111-529000000-0001',NULL),(538,'오징어찌개','오징어찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D106-296000000-0001',NULL),(539,'오징어찜','오징어찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D407-372000000-0001',NULL),(540,'오징어탕수','오징어탕수',NULL,'CHINESE','UNKNOWN','[]','mfds-nutri-std:D412-611000000-0001',NULL),(541,'오징어튀김','오징어튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D212-571000000-0001',NULL),(542,'옥돔구이','옥돔구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-393000000-0001',NULL),(543,'옥수수구이','옥수수구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-394000000-0001',NULL),(544,'옥수수밥','옥수수밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D401-076000000-0001',NULL),(545,'옥수수부침','옥수수부침',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D409-458000000-0001',NULL),(546,'옥수수샐러드','옥수수샐러드',NULL,'OTHER','UNKNOWN','[]','mfds-nutri-std:D214-712000000-0001',NULL),(547,'올갱이국','올갱이국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D305-243000000-0001',NULL),(548,'올갱이국수','올갱이국수',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D303-163000000-0001',NULL),(549,'올갱이해장국','올갱이해장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-316000000-0001',NULL),(550,'완자전','완자전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D109-437050000-0001',NULL),(551,'우동','우동',NULL,'JAPANESE','UNKNOWN','[]','mfds-nutri-std:D103-164400000-0001',NULL),(552,'우동볶음','우동볶음',NULL,'JAPANESE','UNKNOWN','[]','mfds-nutri-std:D103-165000000-0001',NULL),(553,'우럭구이','우럭구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-433000000-0001',NULL),(554,'우럭매운탕','우럭 매운탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-345000000-0001',NULL),(555,'우럭튀김','우럭튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D412-612000000-0001',NULL),(556,'우럭회덮밥','우럭회덮밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D401-029350000-0001',NULL),(557,'우엉양념구이','우엉 양념구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-434000000-0001',NULL),(558,'울면','울면',NULL,'CHINESE','UNKNOWN','[]','mfds-nutri-std:D303-166000000-0001',NULL),(559,'월남쌈','월남쌈',NULL,'OTHER','UNKNOWN','[]','mfds-nutri-std:D103-167000000-0001',NULL),(560,'유부국','유부국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D605-244000000-0001',NULL),(561,'유부된장국','유부 된장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D505-317150000-0001',NULL),(562,'유부초밥','유부 초밥',NULL,'JAPANESE','UNKNOWN','[]','mfds-nutri-std:D401-078000000-0001',NULL),(563,'유산슬','유산슬',NULL,'CHINESE','UNKNOWN','[]','mfds-nutri-std:D110-490000000-0001',NULL),(564,'육개장','육개장',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D105-245000000-0001',NULL),(565,'육회','육회',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D127-762000000-0001',NULL),(566,'육회비빔밥','육회비빔밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D401-079000000-0001',NULL),(567,'율무죽','율무죽',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D304-189000000-0001',NULL),(568,'은대구구이','은대구구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-435000000-0001',NULL),(569,'임연수구이','임연수구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D308-395000000-0001',NULL),(570,'임연수조림','임연수조림',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D511-563000000-0001',NULL),(571,'임연수튀김','임연수튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D412-613000000-0001',NULL),(572,'잉어매운탕','잉어 매운탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-346000000-0001',NULL),(573,'잔멸치튀김','잔멸치 튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D412-614000000-0001',NULL),(574,'잔치국수','잔치국수',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D403-169000000-0001',NULL),(575,'잡곡죽','잡곡죽',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D404-208000000-0001',NULL),(576,'잡채','잡채',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D110-492000000-0001',NULL),(577,'잡채밥','잡채밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D101-033000000-0001',NULL),(578,'잡탕밥','잡탕밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D301-034000000-0001',NULL),(579,'잡탕전골','잡탕전골',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-347000000-0001',NULL),(580,'잣죽','잣죽',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D304-190000000-0001',NULL),(581,'장국국수','장국국수',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D403-195000000-0001',NULL),(582,'장어구이','장어구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D108-396020000-0001',NULL),(583,'장어덮밥','장어 덮밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D401-080000000-0001',NULL),(584,'장어매운탕','장어매운탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-348000000-0001',NULL),(585,'장어양념구이','장어 양념구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-436000000-0001',NULL),(586,'장어초밥','장어 초밥',NULL,'JAPANESE','UNKNOWN','[]','mfds-nutri-std:D401-081000000-0001',NULL),(587,'장어탕','장어탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D105-247000000-0001',NULL),(588,'장어튀김','장어튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D512-615000000-0001',NULL),(589,'재첩국','재첩국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D105-248000000-0001',NULL),(590,'쟁반국수','쟁반국수',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D403-196000000-0001',NULL),(591,'쟁반짜장','쟁반짜장',NULL,'CHINESE','UNKNOWN','[]','mfds-nutri-std:D403-170000000-0001',NULL),(592,'적어구이','적어구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-437000000-0001',NULL),(593,'적어조림','적어조림',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D411-564000000-0001',NULL),(594,'전갱이구이','전갱이구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-438000000-0001',NULL),(595,'전복죽','전복죽',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D104-191000000-0001',NULL),(596,'전복탕','전복탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D305-249000000-0001',NULL),(597,'전어구이','전어구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-397000000-0001',NULL),(598,'전어조림','전어조림',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D411-565000000-0001',NULL),(599,'제육볶음','제육볶음',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D110-465000000-0001',NULL),(600,'조개구이','조개구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D108-398210000-0001',NULL),(601,'조개국','조개국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D105-250000000-0001',NULL),(602,'조개미역국','조개 미역국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-318000000-0001',NULL),(603,'조개탕','조개탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-319000000-0001',NULL),(604,'조기구이','조기구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D108-399000000-0001',NULL),(605,'조기양념구이','조기 양념구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-439000000-0001',NULL),(606,'조기오븐구이','조기 오븐구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-440000000-0001',NULL),(607,'조기조림','조기조림',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D311-533000000-0001',NULL),(608,'조기찌개','조기찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-349000000-0001',NULL),(609,'조기찜','조기찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D307-343000000-0001',NULL),(610,'조기튀김','조기튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D412-616000000-0001',NULL),(611,'족발','족발',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D107-344000000-0001',NULL),(612,'주꾸미볶음','주꾸미볶음',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D310-493000000-0001',NULL),(613,'주꾸미삼겹살','주꾸미삼겹살',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D310-494000000-0001',NULL),(614,'주먹밥','주먹밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D101-035280000-0001',NULL),(615,'중식우동','중식우동',NULL,'CHINESE','UNKNOWN','[]','mfds-nutri-std:D403-171000000-0001',NULL),(616,'중식잡채','중식잡채',NULL,'CHINESE','UNKNOWN','[]','mfds-nutri-std:D410-496000000-0001',NULL),(617,'쥐포튀김','쥐포튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D212-561000000-0001',NULL),(618,'지리탕','지리탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D305-251090000-0001',NULL),(619,'짜장밥','짜장밥',NULL,'CHINESE','UNKNOWN','[]','mfds-nutri-std:D101-031000000-0001',NULL),(620,'짬뽕라면','짬뽕라면',NULL,'CHINESE','UNKNOWN','[]','mfds-nutri-std:D403-198000000-0001',NULL),(621,'짬뽕밥','짬뽕밥',NULL,'CHINESE','UNKNOWN','[]','mfds-nutri-std:D101-037000000-0001',NULL),(622,'쫄면','쫄면',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D103-173000000-0001',NULL),(623,'쫄볶이','쫄볶이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D410-497000000-0001',NULL),(624,'차돌박이구이','차돌박이구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D308-400120000-0001',NULL),(625,'참깨죽','참깨죽',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D304-192000000-0001',NULL),(626,'참치강정','참치강정',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D512-617000000-0001',NULL),(627,'참치구이','참치구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D108-401060000-0001',NULL),(628,'참치덮밥','참치덮밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D401-040000000-0001',NULL),(629,'참치미역국','참치 미역국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-320000000-0001',NULL),(630,'참치샐러드','참치 샐러드',NULL,'OTHER','UNKNOWN','[]','mfds-nutri-std:D414-717000000-0001',NULL),(631,'참치완자전','참치 완자전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D509-459000000-0001',NULL),(632,'참치죽','참치죽',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D304-193000000-0001',NULL),(633,'참치찌개','참치찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-350000000-0001',NULL),(634,'참치회덮밥','참치회덮밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D401-041350000-0001',NULL),(635,'찹쌀죽','찹쌀죽',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D504-209000000-0001',NULL),(636,'채소꼬치구이','채소 꼬치구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-442000000-0001',NULL),(637,'채소밥','채소밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D501-082000000-0001',NULL),(638,'채소전','채소전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D109-439000000-0001',NULL),(639,'채소죽','채소죽',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D104-194000000-0001',NULL),(640,'채소튀김','채소튀김',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D412-618000000-0001',NULL),(641,'청국장찌개','청국장찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D106-297000000-0001',NULL),(642,'청어구이','청어구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-443000000-0001',NULL),(643,'청포묵국','청포묵국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D505-321000000-0001',NULL),(644,'초당순두부','초당순두부',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D305-252000000-0001',NULL),(645,'추어탕','추어탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D106-298000000-0001',NULL),(646,'충무김밥','충무김밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D301-043000000-0001',NULL),(647,'치즈스파게티','치즈 스파게티',NULL,'WESTERN','UNKNOWN','[]','mfds-nutri-std:D403-199500000-0001',NULL),(648,'치킨가스','치킨가스',NULL,'JAPANESE','UNKNOWN','[]','mfds-nutri-std:D312-565000000-0001',NULL),(649,'치킨데리야끼','치킨데리야끼',NULL,'JAPANESE','UNKNOWN','[]','mfds-nutri-std:D108-402000000-0001',NULL),(650,'칠면조구이','칠면조구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-444000000-0001',NULL),(651,'카레라이스','카레라이스',NULL,'OTHER','UNKNOWN','[]','mfds-nutri-std:D101-044000000-0001',NULL),(652,'칼국수','칼국수',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D103-174000000-0001',NULL),(653,'캘리포니아롤','캘리포니아롤',NULL,'JAPANESE','UNKNOWN','[]','mfds-nutri-std:D301-045000000-0001',NULL),(654,'코다리조림','코다리조림',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D111-535000000-0001',NULL),(655,'코다리찜','코다리찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D107-345000000-0001',NULL),(656,'콘치즈구이','콘치즈구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D308-403000000-0001',NULL),(657,'콩국수','콩국수',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D103-175000000-0001',NULL),(658,'콩나물국','콩나물국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D105-253000000-0001',NULL),(659,'콩나물국밥','콩나물국밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D401-046000000-0001',NULL),(660,'콩나물된장국','콩나물 된장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D505-322000000-0001',NULL),(661,'콩나물밥','콩나물밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D101-047000000-0001',NULL),(662,'콩나물선짓국','콩나물 선짓국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-323460000-0001',NULL),(663,'콩나물찌개','콩나물찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-351000000-0001',NULL),(664,'콩나물찜','콩나물찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D107-346220000-0001',NULL),(665,'콩나물황태국','콩나물 황태국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-324000000-0001',NULL),(666,'콩비지찌개','콩비지찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D106-299000000-0001',NULL),(667,'키조개구이','키조개구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D408-445000000-0001',NULL),(668,'탄탄면','탄탄면',NULL,'CHINESE','UNKNOWN','[]','mfds-nutri-std:D303-176000000-0001',NULL),(669,'탕수어','탕수어',NULL,'CHINESE','UNKNOWN','[]','mfds-nutri-std:D412-619000000-0001',NULL),(670,'탕수육','탕수육',NULL,'CHINESE','UNKNOWN','[]','mfds-nutri-std:D112-566120000-0001',NULL),(671,'토란국','토란국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D105-255000000-0001',NULL),(672,'토스트','토스트',NULL,'WESTERN','UNKNOWN','[]','mfds-nutri-std:D202-115000000-0001',NULL),(673,'트위스터샌드위치','트위스터 샌드위치',NULL,'WESTERN','UNKNOWN','[]','mfds-nutri-std:D402-146000000-0001',NULL),(674,'파강회','파강회',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D426-758000000-0001',NULL),(675,'파래전','파래전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D409-440000000-0001',NULL),(676,'파전','파전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D109-441110000-0001',NULL),(677,'팔보채','팔보채',NULL,'CHINESE','UNKNOWN','[]','mfds-nutri-std:D110-499000000-0001',NULL),(678,'팟타이','팟타이',NULL,'OTHER','UNKNOWN','[]','mfds-nutri-std:D303-177000000-0001',NULL),(679,'팥죽','팥죽',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D104-195000000-0001',NULL),(680,'폭찹','폭찹',NULL,'WESTERN','UNKNOWN','[]','mfds-nutri-std:D510-531000000-0001',NULL),(681,'풋고추찜','풋고추찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D107-347000000-0001',NULL),(682,'하이라이스','하이라이스',NULL,'WESTERN','UNKNOWN','[]','mfds-nutri-std:D101-049000000-0001',NULL),(683,'함박스테이크','함박스테이크',NULL,'WESTERN','UNKNOWN','[]','mfds-nutri-std:D108-404000000-0001',NULL),(684,'핫도그','핫도그',NULL,'WESTERN','UNKNOWN','[]','mfds-nutri-std:D202-122000000-0001',NULL),(685,'해물덮밥','해물 덮밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D401-084000000-0001',NULL),(686,'해물된장국','해물 된장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-325000000-0001',NULL),(687,'해물매운탕','해물 매운탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-352000000-0001',NULL),(688,'해물볶음','해물볶음',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D310-502000000-0001',NULL),(689,'해물스파게티','해물 스파게티',NULL,'WESTERN','UNKNOWN','[]','mfds-nutri-std:D403-200000000-0001',NULL),(690,'해물완자전','해물 완자전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D409-460000000-0001',NULL),(691,'해물전골','해물전골',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-353000000-0001',NULL),(692,'해물찜','해물찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D307-348000000-0001',NULL),(693,'해물채소전','해물 채소전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D509-461000000-0001',NULL),(694,'해물칼국수','해물칼국수',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D403-178000000-0001',NULL),(695,'해물콩나물찜','해물콩나물찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D407-349000000-0001',NULL),(696,'해물탕','해물탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D306-300000000-0001',NULL),(697,'해물파전','해물파전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D309-442000000-0001',NULL),(698,'해신탕','해신탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D306-301000000-0001',NULL),(699,'해장국','해장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D105-256210000-0001',NULL),(700,'해파리냉채','해파리냉채',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D414-723000000-0001',NULL),(701,'햄샌드위치','햄샌드위치',NULL,'WESTERN','UNKNOWN','[]','mfds-nutri-std:D402-149000000-0001',NULL),(702,'햄샐러드','햄샐러드',NULL,'OTHER','UNKNOWN','[]','mfds-nutri-std:D414-724000000-0001',NULL),(703,'현미죽','현미죽',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D304-196000000-0001',NULL),(704,'호박된장국','호박 된장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-326000000-0001',NULL),(705,'호박잎된장국','호박잎 된장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D505-327000000-0001',NULL),(706,'호박전','호박전',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D309-445000000-0001',NULL),(707,'호박죽','호박죽',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D104-197000000-0001',NULL),(708,'호박찌개','호박찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D106-302010000-0001',NULL),(709,'홍어찌개','홍어찌개',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D406-354000000-0001',NULL),(710,'홍어찜','홍어찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D407-350000000-0001',NULL),(711,'홍합무국','홍합 무국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D505-328000000-0001',NULL),(712,'홍합미나리죽','홍합 미나리죽',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D404-210000000-0001',NULL),(713,'홍합미역국','홍합 미역국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D405-329000000-0001',NULL),(714,'홍합산적','홍합산적',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D309-446000000-0001',NULL),(715,'홍합소고기죽','홍합 소고기죽',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D404-211000000-0001',NULL),(716,'홍합탕','홍합탕',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D305-257430000-0001',NULL),(717,'화양적','화양적',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D309-447000000-0001',NULL),(718,'황태구이','황태구이',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D308-405000000-0001',NULL),(719,'황태콩나물찜','황태콩나물찜',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D407-351000000-0001',NULL),(720,'황태해장국','황태해장국',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D305-258000000-0001',NULL),(721,'회냉면','회냉면',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D403-201000000-0001',NULL),(722,'회덮밥','회덮밥',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D101-051200000-0001',NULL),(723,'훈제오리','훈제오리',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D308-406000000-0001',NULL),(724,'훠궈','훠궈',NULL,'CHINESE','UNKNOWN','[]','mfds-nutri-std:D306-303180000-0001',NULL),(725,'흑임자죽','흑임자죽',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D104-198000000-0001',NULL),(726,'흰죽','흰죽',NULL,'KOREAN','UNKNOWN','[]','mfds-nutri-std:D304-186000000-0001',NULL);
/*!40000 ALTER TABLE `menu` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `menu_alias`
--

DROP TABLE IF EXISTS `menu_alias`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `menu_alias` (
  `alias_key` varchar(120) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
  `menu_id` bigint NOT NULL,
  PRIMARY KEY (`alias_key`),
  KEY `menu_id` (`menu_id`),
  CONSTRAINT `menu_alias_ibfk_1` FOREIGN KEY (`menu_id`) REFERENCES `menu` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `menu_alias`
--

LOCK TABLES `menu_alias` WRITE;
/*!40000 ALTER TABLE `menu_alias` DISABLE KEYS */;
INSERT INTO `menu_alias` VALUES ('자장면',8),('돈까스',13),('버거',16),('닭튀김',17),('가자미 매운탕',24),('간자장',31),('감자 된장국',44),('감자샐러드 샌드위치',48),('감자 소고기찌개',49),('감자 호박된장국',55),('개고기 수육',56),('건새우 미역국',60),('계란 덮밥',65),('고디국(다슬기맑은국)',76),('광어 매운탕',89),('굴 국밥',94),('굴 두부찌개',95),('굴 미역국',96),('근대 된장국',104),('김치 고기만두',108),('김치 돼지고기볶음',110),('김치 된장국',111),('김치 볶음밥',113),('김치 청국장찌개',118),('김치 콩나물국',119),('꼬치구치',128),('꽃게 매운탕',133),('꽈리고추 오징어조림',138),('나폴리탄 스파게티',142),('낙지 덮밥',143),('낙지 비빔밥',145),('낙지 삼겹살 볶음',146),('낙지탕(맑은탕)',149),('냉이 된장국',154),('느타리버섯 구이',159),('다슬기 된장국',161),('단호박 샐러드',162),('달걀 샐러드',165),('달래 된장국',168),('닭가슴살 샐러드',169),('닭고기 덮밥',172),('닭고기 미역국',173),('닭고기 샐러드',174),('닭고기 탕수',176),('닭튀김 샐러드',197),('대구 매운탕',198),('대합 미역국',205),('도미 매운탕',214),('돌솥 비빔밥',217),('동태 매운탕',220),('돼지고기 꼬치구이',233),('돼지고기 덮밥',234),('돼지고기 스테이크',236),('두부 달걀찜',248),('두부 달걀탕',249),('두부 된장국',250),('두부 명란찌개',251),('두부 애호박찌개',252),('두부 청국장찌개',257),('두부 탕수',258),('리소토',272),('리소토/리조또',272),('마카로니 샐러드',273),('메기 매운탕',286),('멸치 미역국',294),('명태 매운탕',297),('모듬 김밥',298),('모듬 초밥',301),('무 된장국',306),('무 북어국',308),('미역 된장국',321),('미트 스파게티',322),('민어 매운탕',324),('바지락 된장국',328),('바지락 미역국',329),('바지락 수제비',330),('배추 된장국',334),('버섯 덮밥',341),('버섯 매운탕',342),('버섯 샤브샤브',343),('복 매운탕',354),('볶음 우동',360),('볼락 매운탕',361),('붕어 매운탕',374),('비빔 잡곡밥',380),('삼치 양념구이',391),('삼치 카레구이',394),('새송이버섯 구이',396),('새싹 샐러드',398),('새우 탕수',405),('섞어찌개(모듬찌개)',412),('소간 채소볶음',418),('소갈비 구이',419),('소고기 감자죽',421),('소고기 국밥',423),('소고기 덮밥',424),('소고기 두부국',425),('소고기 떡찜',426),('소고기 무국',427),('소고기 미역국',428),('소고기 샌드위치',432),('소고기 샤브샤브',433),('소고기 완자전',435),('소곱창 구이',441),('소곱창 볶음',442),('소등심 스테이크',445),('송어 매운탕',452),('순 현미밥',460),('숭어 매운탕',461),('시금치 된장국',466),('시래기 된장국',467),('쑥 된장국',468),('쑥전(부침개)',469),('아귀 매운탕',472),('아욱 된장국',475),('애호박 감자된장국',478),('애호박 된장국',479),('양념 돼지고기튀김',485),('양배추 된장국',487),('양배추 사과 샐러드',488),('양배추 샐러드',489),('양배추오이 샐러드',490),('양상추 샐러드',491),('양송이 덮밥',492),('양파 소고기전',496),('어묵 매운탕',498),('어묵 우동',499),('어묵국(어묵탕)',501),('얼갈이 된장국',506),('열무 된장국',516),('열무 비빔밥',517),('오리 간장불고기',520),('오징어 덮밥',532),('우럭 매운탕',554),('우엉 양념구이',557),('유부 된장국',561),('유부 초밥',562),('잉어 매운탕',572),('잔멸치 튀김',573),('장어 덮밥',583),('장어 양념구이',585),('장어 초밥',586),('돼지고기볶음(제육볶음)',599),('조개 미역국',602),('조기 양념구이',605),('조기 오븐구이',606),('자장밥',619),('참치 미역국',629),('참치 샐러드',630),('참치 완자전',631),('채소 꼬치구이',636),('치즈 스파게티',647),('콩나물 국밥',659),('콩나물 된장국',660),('콩나물 선짓국',662),('콩나물 황태국',665),('트위스터 샌드위치',673),('해물 덮밥',685),('해물 된장국',686),('해물 매운탕',687),('해물 스파게티',689),('해물 완자전',690),('해물 채소전',693),('호박 된장국',704),('호박잎 된장국',705),('홍합 무국',711),('홍합 미나리죽',712),('홍합 미역국',713),('홍합 소고기죽',715),('홍합국(홍합탕)',716),('흑임자 죽',725),('쌀죽(흰죽)',726);
/*!40000 ALTER TABLE `menu_alias` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `menu_group`
--

DROP TABLE IF EXISTS `menu_group`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `menu_group` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `owner_id` bigint NOT NULL,
  `name` varchar(40) NOT NULL,
  `invite_hash` binary(32) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `invite_hash` (`invite_hash`),
  KEY `owner_id` (`owner_id`),
  CONSTRAINT `menu_group_ibfk_1` FOREIGN KEY (`owner_id`) REFERENCES `app_user` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `menu_group`
--

LOCK TABLES `menu_group` WRITE;
/*!40000 ALTER TABLE `menu_group` DISABLE KEYS */;
INSERT INTO `menu_group` VALUES (1,1,'동아리용',_binary '�؋�89��\0�\�{Z�xZc\�\�E\�\�۾�	!q');
/*!40000 ALTER TABLE `menu_group` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `participant`
--

DROP TABLE IF EXISTS `participant`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `participant` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `room_id` bigint NOT NULL,
  `user_id` bigint DEFAULT NULL,
  `guest_id` bigint DEFAULT NULL,
  `merged_into` bigint DEFAULT NULL,
  `nickname` varchar(20) NOT NULL,
  `joined_at` datetime(6) NOT NULL,
  `last_seen_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `room_id` (`room_id`,`id`),
  UNIQUE KEY `room_id_2` (`room_id`,`user_id`),
  UNIQUE KEY `room_id_3` (`room_id`,`guest_id`),
  KEY `user_id` (`user_id`),
  KEY `guest_id` (`guest_id`),
  KEY `room_id_4` (`room_id`,`merged_into`),
  CONSTRAINT `participant_ibfk_1` FOREIGN KEY (`room_id`) REFERENCES `battle_room` (`id`),
  CONSTRAINT `participant_ibfk_2` FOREIGN KEY (`user_id`) REFERENCES `app_user` (`id`),
  CONSTRAINT `participant_ibfk_3` FOREIGN KEY (`guest_id`) REFERENCES `guest_identity` (`id`),
  CONSTRAINT `participant_ibfk_4` FOREIGN KEY (`room_id`, `merged_into`) REFERENCES `participant` (`room_id`, `id`),
  CONSTRAINT `participant_chk_1` CHECK (((`user_id` is null) <> (`guest_id` is null)))
) ENGINE=InnoDB AUTO_INCREMENT=16 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `participant`
--

LOCK TABLES `participant` WRITE;
/*!40000 ALTER TABLE `participant` DISABLE KEYS */;
INSERT INTO `participant` VALUES (1,1,1,NULL,NULL,'민지','2026-12-08 12:16:04.199000','2026-12-08 12:16:04.199000'),(2,1,2,NULL,NULL,'준호','2026-12-08 12:16:04.396000','2026-12-08 12:16:04.396000'),(3,1,3,NULL,NULL,'수아','2026-12-08 12:16:04.427000','2026-12-08 12:16:04.427000'),(4,2,1,NULL,NULL,'민지','2026-12-08 12:16:05.171000','2026-12-08 12:16:05.171000'),(5,2,2,NULL,NULL,'준호','2026-12-08 12:16:05.289000','2026-12-08 12:16:05.289000'),(6,2,3,NULL,NULL,'수아','2026-12-08 12:16:05.315000','2026-12-08 12:16:05.315000'),(7,3,1,NULL,NULL,'민지','2026-12-08 12:16:05.643000','2026-12-08 12:16:05.643000'),(8,3,2,NULL,NULL,'준호','2026-12-08 12:16:05.741000','2026-12-08 12:16:05.741000'),(9,3,3,NULL,NULL,'수아','2026-12-08 12:16:05.763000','2026-12-08 12:16:05.763000'),(10,4,1,NULL,NULL,'민지','2026-12-08 12:16:06.179000','2026-12-08 12:16:06.179000'),(11,4,2,NULL,NULL,'준호','2026-12-08 12:16:06.260000','2026-12-08 12:16:06.260000'),(12,4,3,NULL,NULL,'수아','2026-12-08 12:16:06.276000','2026-12-08 12:16:06.276000'),(13,5,1,NULL,NULL,'민지','2026-12-08 12:16:06.480000','2026-12-08 12:16:06.480000'),(14,5,2,NULL,NULL,'준호','2026-12-08 12:16:06.557000','2026-12-08 12:16:06.557000'),(15,5,3,NULL,NULL,'수아','2026-12-08 12:16:06.572000','2026-12-08 12:16:06.572000');
/*!40000 ALTER TABLE `participant` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `room_decision`
--

DROP TABLE IF EXISTS `room_decision`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `room_decision` (
  `room_id` bigint NOT NULL,
  `room_menu_id` bigint NOT NULL,
  `method` varchar(24) NOT NULL,
  `decided_at` datetime(6) NOT NULL,
  PRIMARY KEY (`room_id`),
  KEY `room_id` (`room_id`,`room_menu_id`),
  CONSTRAINT `room_decision_ibfk_1` FOREIGN KEY (`room_id`, `room_menu_id`) REFERENCES `room_menu` (`room_id`, `id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `room_decision`
--

LOCK TABLES `room_decision` WRITE;
/*!40000 ALTER TABLE `room_decision` DISABLE KEYS */;
INSERT INTO `room_decision` VALUES (1,14,'MAJORITY','2026-12-08 12:16:05.114000'),(2,42,'VETO_SINGLE','2026-12-08 12:16:05.595000'),(3,59,'MAJORITY','2026-12-08 12:16:06.150000'),(4,65,'VETO_SINGLE','2026-12-08 12:16:06.445000'),(5,95,'VETO_SINGLE','2026-12-08 12:16:06.739000');
/*!40000 ALTER TABLE `room_decision` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `room_game`
--

DROP TABLE IF EXISTS `room_game`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `room_game` (
  `room_id` bigint NOT NULL,
  `game_type` varchar(20) DEFAULT NULL,
  `candidates` json NOT NULL,
  `support_deadline` datetime(6) NOT NULL,
  `start_at` datetime(6) DEFAULT NULL,
  `play_deadline` datetime(6) DEFAULT NULL,
  `result` json DEFAULT NULL,
  PRIMARY KEY (`room_id`),
  CONSTRAINT `room_game_ibfk_1` FOREIGN KEY (`room_id`) REFERENCES `battle_room` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `room_game`
--

LOCK TABLES `room_game` WRITE;
/*!40000 ALTER TABLE `room_game` DISABLE KEYS */;
/*!40000 ALTER TABLE `room_game` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `room_menu`
--

DROP TABLE IF EXISTS `room_menu`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `room_menu` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `room_id` bigint NOT NULL,
  `catalog_menu_id` bigint DEFAULT NULL,
  `name_key` varchar(120) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
  `name` varchar(60) NOT NULL,
  `name_en` varchar(100) DEFAULT NULL,
  `category` varchar(20) NOT NULL,
  `origin` enum('DEFAULT','GROUP','CSV','CATALOG','CUSTOM') NOT NULL,
  `position` smallint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `room_id` (`room_id`,`id`),
  UNIQUE KEY `room_id_2` (`room_id`,`name_key`),
  UNIQUE KEY `room_id_3` (`room_id`,`position`),
  KEY `catalog_menu_id` (`catalog_menu_id`),
  CONSTRAINT `room_menu_ibfk_1` FOREIGN KEY (`room_id`) REFERENCES `battle_room` (`id`),
  CONSTRAINT `room_menu_ibfk_2` FOREIGN KEY (`catalog_menu_id`) REFERENCES `menu` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=103 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `room_menu`
--

LOCK TABLES `room_menu` WRITE;
/*!40000 ALTER TABLE `room_menu` DISABLE KEYS */;
INSERT INTO `room_menu` VALUES (1,1,1,'떡볶이','떡볶이','Tteokbokki','KOREAN','GROUP',1),(2,1,2,'김밥','김밥','Gimbap','KOREAN','GROUP',2),(3,1,3,'김치찌개','김치찌개','Kimchi Stew','KOREAN','GROUP',3),(4,1,4,'삼겹살','삼겹살','Grilled Pork Belly','KOREAN','GROUP',4),(5,1,5,'국밥','국밥','Gukbap','KOREAN','GROUP',5),(6,1,6,'비빔밥','비빔밥','Bibimbap','KOREAN','GROUP',6),(7,1,7,'닭갈비','닭갈비','Dakgalbi','KOREAN','GROUP',7),(8,1,8,'짜장면','짜장면','Jajangmyeon','CHINESE','GROUP',8),(9,1,9,'짬뽕','짬뽕','Jjamppong','CHINESE','GROUP',9),(10,1,10,'마라탕','마라탕','Malatang','CHINESE','GROUP',10),(11,1,11,'초밥','초밥','Sushi','JAPANESE','GROUP',11),(12,1,12,'라멘','라멘','Ramen','JAPANESE','GROUP',12),(13,1,13,'돈가스','돈가스','Pork Cutlet','JAPANESE','GROUP',13),(14,1,14,'피자','피자','Pizza','WESTERN','GROUP',14),(15,1,15,'파스타','파스타','Pasta','WESTERN','GROUP',15),(16,1,16,'햄버거','햄버거','Burger','WESTERN','GROUP',16),(17,1,17,'치킨','치킨','Fried Chicken','OTHER','GROUP',17),(18,1,18,'쌀국수','쌀국수','Pho','OTHER','GROUP',18),(19,1,19,'샤브샤브','샤브샤브','Shabu-shabu','OTHER','GROUP',19),(20,1,20,'샐러드','샐러드','Salad','OTHER','GROUP',20),(21,1,NULL,'마라샹궈','마라샹궈',NULL,'CHINESE','CUSTOM',21),(22,2,1,'떡볶이','떡볶이','Tteokbokki','KOREAN','GROUP',1),(23,2,2,'김밥','김밥','Gimbap','KOREAN','GROUP',2),(24,2,3,'김치찌개','김치찌개','Kimchi Stew','KOREAN','GROUP',3),(25,2,4,'삼겹살','삼겹살','Grilled Pork Belly','KOREAN','GROUP',4),(26,2,5,'국밥','국밥','Gukbap','KOREAN','GROUP',5),(27,2,6,'비빔밥','비빔밥','Bibimbap','KOREAN','GROUP',6),(28,2,7,'닭갈비','닭갈비','Dakgalbi','KOREAN','GROUP',7),(29,2,8,'짜장면','짜장면','Jajangmyeon','CHINESE','GROUP',8),(30,2,9,'짬뽕','짬뽕','Jjamppong','CHINESE','GROUP',9),(31,2,10,'마라탕','마라탕','Malatang','CHINESE','GROUP',10),(32,2,11,'초밥','초밥','Sushi','JAPANESE','GROUP',11),(33,2,12,'라멘','라멘','Ramen','JAPANESE','GROUP',12),(34,2,13,'돈가스','돈가스','Pork Cutlet','JAPANESE','GROUP',13),(35,2,14,'피자','피자','Pizza','WESTERN','GROUP',14),(36,2,15,'파스타','파스타','Pasta','WESTERN','GROUP',15),(37,2,16,'햄버거','햄버거','Burger','WESTERN','GROUP',16),(38,2,17,'치킨','치킨','Fried Chicken','OTHER','GROUP',17),(39,2,18,'쌀국수','쌀국수','Pho','OTHER','GROUP',18),(40,2,19,'샤브샤브','샤브샤브','Shabu-shabu','OTHER','GROUP',19),(41,2,20,'샐러드','샐러드','Salad','OTHER','GROUP',20),(42,2,NULL,'마라샹궈','마라샹궈',NULL,'CHINESE','CUSTOM',21),(43,3,1,'떡볶이','떡볶이','Tteokbokki','KOREAN','GROUP',1),(44,3,2,'김밥','김밥','Gimbap','KOREAN','GROUP',2),(45,3,3,'김치찌개','김치찌개','Kimchi Stew','KOREAN','GROUP',3),(46,3,4,'삼겹살','삼겹살','Grilled Pork Belly','KOREAN','GROUP',4),(47,3,5,'국밥','국밥','Gukbap','KOREAN','GROUP',5),(48,3,6,'비빔밥','비빔밥','Bibimbap','KOREAN','GROUP',6),(49,3,7,'닭갈비','닭갈비','Dakgalbi','KOREAN','GROUP',7),(50,3,8,'짜장면','짜장면','Jajangmyeon','CHINESE','GROUP',8),(51,3,9,'짬뽕','짬뽕','Jjamppong','CHINESE','GROUP',9),(52,3,10,'마라탕','마라탕','Malatang','CHINESE','GROUP',10),(53,3,11,'초밥','초밥','Sushi','JAPANESE','GROUP',11),(54,3,12,'라멘','라멘','Ramen','JAPANESE','GROUP',12),(55,3,13,'돈가스','돈가스','Pork Cutlet','JAPANESE','GROUP',13),(56,3,14,'피자','피자','Pizza','WESTERN','GROUP',14),(57,3,15,'파스타','파스타','Pasta','WESTERN','GROUP',15),(58,3,16,'햄버거','햄버거','Burger','WESTERN','GROUP',16),(59,3,17,'치킨','치킨','Fried Chicken','OTHER','GROUP',17),(60,3,18,'쌀국수','쌀국수','Pho','OTHER','GROUP',18),(61,3,19,'샤브샤브','샤브샤브','Shabu-shabu','OTHER','GROUP',19),(62,3,20,'샐러드','샐러드','Salad','OTHER','GROUP',20),(63,4,1,'떡볶이','떡볶이','Tteokbokki','KOREAN','GROUP',1),(64,4,2,'김밥','김밥','Gimbap','KOREAN','GROUP',2),(65,4,3,'김치찌개','김치찌개','Kimchi Stew','KOREAN','GROUP',3),(66,4,4,'삼겹살','삼겹살','Grilled Pork Belly','KOREAN','GROUP',4),(67,4,5,'국밥','국밥','Gukbap','KOREAN','GROUP',5),(68,4,6,'비빔밥','비빔밥','Bibimbap','KOREAN','GROUP',6),(69,4,7,'닭갈비','닭갈비','Dakgalbi','KOREAN','GROUP',7),(70,4,8,'짜장면','짜장면','Jajangmyeon','CHINESE','GROUP',8),(71,4,9,'짬뽕','짬뽕','Jjamppong','CHINESE','GROUP',9),(72,4,10,'마라탕','마라탕','Malatang','CHINESE','GROUP',10),(73,4,11,'초밥','초밥','Sushi','JAPANESE','GROUP',11),(74,4,12,'라멘','라멘','Ramen','JAPANESE','GROUP',12),(75,4,13,'돈가스','돈가스','Pork Cutlet','JAPANESE','GROUP',13),(76,4,14,'피자','피자','Pizza','WESTERN','GROUP',14),(77,4,15,'파스타','파스타','Pasta','WESTERN','GROUP',15),(78,4,16,'햄버거','햄버거','Burger','WESTERN','GROUP',16),(79,4,17,'치킨','치킨','Fried Chicken','OTHER','GROUP',17),(80,4,18,'쌀국수','쌀국수','Pho','OTHER','GROUP',18),(81,4,19,'샤브샤브','샤브샤브','Shabu-shabu','OTHER','GROUP',19),(82,4,20,'샐러드','샐러드','Salad','OTHER','GROUP',20),(83,5,1,'떡볶이','떡볶이','Tteokbokki','KOREAN','GROUP',1),(84,5,2,'김밥','김밥','Gimbap','KOREAN','GROUP',2),(85,5,3,'김치찌개','김치찌개','Kimchi Stew','KOREAN','GROUP',3),(86,5,4,'삼겹살','삼겹살','Grilled Pork Belly','KOREAN','GROUP',4),(87,5,5,'국밥','국밥','Gukbap','KOREAN','GROUP',5),(88,5,6,'비빔밥','비빔밥','Bibimbap','KOREAN','GROUP',6),(89,5,7,'닭갈비','닭갈비','Dakgalbi','KOREAN','GROUP',7),(90,5,8,'짜장면','짜장면','Jajangmyeon','CHINESE','GROUP',8),(91,5,9,'짬뽕','짬뽕','Jjamppong','CHINESE','GROUP',9),(92,5,10,'마라탕','마라탕','Malatang','CHINESE','GROUP',10),(93,5,11,'초밥','초밥','Sushi','JAPANESE','GROUP',11),(94,5,12,'라멘','라멘','Ramen','JAPANESE','GROUP',12),(95,5,13,'돈가스','돈가스','Pork Cutlet','JAPANESE','GROUP',13),(96,5,14,'피자','피자','Pizza','WESTERN','GROUP',14),(97,5,15,'파스타','파스타','Pasta','WESTERN','GROUP',15),(98,5,16,'햄버거','햄버거','Burger','WESTERN','GROUP',16),(99,5,17,'치킨','치킨','Fried Chicken','OTHER','GROUP',17),(100,5,18,'쌀국수','쌀국수','Pho','OTHER','GROUP',18),(101,5,19,'샤브샤브','샤브샤브','Shabu-shabu','OTHER','GROUP',19),(102,5,20,'샐러드','샐러드','Salad','OTHER','GROUP',20);
/*!40000 ALTER TABLE `room_menu` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `room_phase`
--

DROP TABLE IF EXISTS `room_phase`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `room_phase` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `room_id` bigint NOT NULL,
  `kind` enum('SUGGEST','VETO','MAJORITY') NOT NULL,
  `attempt` int NOT NULL,
  `opened_at` datetime(6) NOT NULL,
  `closed_at` datetime(6) DEFAULT NULL,
  `candidates` json NOT NULL,
  `outcome` json DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `room_id` (`room_id`,`id`),
  UNIQUE KEY `room_id_2` (`room_id`,`kind`,`attempt`),
  CONSTRAINT `room_phase_ibfk_1` FOREIGN KEY (`room_id`) REFERENCES `battle_room` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=13 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `room_phase`
--

LOCK TABLES `room_phase` WRITE;
/*!40000 ALTER TABLE `room_phase` DISABLE KEYS */;
INSERT INTO `room_phase` VALUES (1,1,'SUGGEST',1,'2026-12-08 12:16:04.463000','2026-12-08 12:16:04.739000','[1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20]','{\"next\": [14, 17, 21], \"counts\": {\"14\": 1, \"17\": 1, \"21\": 1}, \"members\": 3, \"reasons\": {}, \"submitted\": 3}'),(2,1,'VETO',1,'2026-12-08 12:16:04.739000','2026-12-08 12:16:04.929000','[14, 17, 21]','{\"next\": [14, 17, 21], \"counts\": {}, \"members\": 3, \"reasons\": {}, \"submitted\": 3}'),(3,1,'MAJORITY',1,'2026-12-08 12:16:04.998000','2026-12-08 12:16:05.114000','[14, 17, 21]','{\"next\": [14], \"counts\": {\"14\": 2, \"17\": 1}, \"members\": 3, \"reasons\": {}, \"submitted\": 3}'),(4,2,'SUGGEST',1,'2026-12-08 12:16:05.343000','2026-12-08 12:16:05.461000','[22, 23, 24, 25, 26, 27, 28, 29, 30, 31, 32, 33, 34, 35, 36, 37, 38, 39, 40, 41]','{\"next\": [22, 23, 42], \"counts\": {\"22\": 2, \"23\": 1, \"42\": 1}, \"members\": 3, \"reasons\": {}, \"submitted\": 3}'),(5,2,'VETO',1,'2026-12-08 12:16:05.461000','2026-12-08 12:16:05.595000','[22, 23, 42]','{\"next\": [42], \"counts\": {}, \"members\": 3, \"reasons\": {\"22\": {\"CANNOT_EAT\": [\"민지\"]}, \"23\": {\"PREFERENCE\": [\"민지\"]}}, \"submitted\": 3}'),(6,3,'SUGGEST',1,'2026-12-08 12:16:05.789000','2026-12-08 12:16:05.891000','[43, 44, 45, 46, 47, 48, 49, 50, 51, 52, 53, 54, 55, 56, 57, 58, 59, 60, 61, 62]','{\"next\": [45, 56, 59], \"counts\": {\"45\": 1, \"56\": 1, \"59\": 2}, \"members\": 3, \"reasons\": {}, \"submitted\": 3}'),(7,3,'VETO',1,'2026-12-08 12:16:05.891000','2026-12-08 12:16:06.043000','[45, 56, 59]','{\"next\": [56, 59], \"counts\": {}, \"members\": 3, \"reasons\": {\"45\": {\"PREFERENCE\": [\"민지\"]}}, \"submitted\": 3}'),(8,3,'MAJORITY',1,'2026-12-08 12:16:06.081000','2026-12-08 12:16:06.150000','[56, 59]','{\"next\": [59], \"counts\": {\"56\": 1, \"59\": 2}, \"members\": 3, \"reasons\": {}, \"submitted\": 3}'),(9,4,'SUGGEST',1,'2026-12-08 12:16:06.292000','2026-12-08 12:16:06.362000','[63, 64, 65, 66, 67, 68, 69, 70, 71, 72, 73, 74, 75, 76, 77, 78, 79, 80, 81, 82]','{\"next\": [65, 68, 73], \"counts\": {\"65\": 1, \"68\": 1, \"73\": 1}, \"members\": 3, \"reasons\": {}, \"submitted\": 3}'),(10,4,'VETO',1,'2026-12-08 12:16:06.362000','2026-12-08 12:16:06.445000','[65, 68, 73]','{\"next\": [65], \"counts\": {}, \"members\": 3, \"reasons\": {\"68\": {\"PREFERENCE\": [\"민지\"]}, \"73\": {\"CANNOT_EAT\": [\"민지\"]}}, \"submitted\": 3}'),(11,5,'SUGGEST',1,'2026-12-08 12:16:06.589000','2026-12-08 12:16:06.653000','[83, 84, 85, 86, 87, 88, 89, 90, 91, 92, 93, 94, 95, 96, 97, 98, 99, 100, 101, 102]','{\"next\": [90, 94, 95], \"counts\": {\"90\": 1, \"94\": 1, \"95\": 1}, \"members\": 3, \"reasons\": {}, \"submitted\": 3}'),(12,5,'VETO',1,'2026-12-08 12:16:06.653000','2026-12-08 12:16:06.739000','[90, 94, 95]','{\"next\": [95], \"counts\": {}, \"members\": 3, \"reasons\": {\"90\": {\"PREFERENCE\": [\"민지\"]}, \"94\": {\"PREFERENCE\": [\"민지\"]}}, \"submitted\": 3}');
/*!40000 ALTER TABLE `room_phase` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Dumping routines for database 'menu_battle_build'
--
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed
