-- Complete sport_store database install: schema, current dump data, and Salespoint backfill.
-- Source data: Downloads/sport_store (5).sql.
-- Run on a NEW/EMPTY database. For an existing database, back up first and run
-- migrate_salespoint_catalog_inventory.sql only; do not re-import this full dump.
CREATE DATABASE IF NOT EXISTS `sport_store`
  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE `sport_store`;
SET NAMES utf8mb4;
-- phpMyAdmin SQL Dump
-- version 5.2.1
-- https://www.phpmyadmin.net/
--
-- Host: 127.0.0.1
-- Generation Time: Jan 01, 2027 at 06:39 AM
-- Server version: 10.4.32-MariaDB
-- PHP Version: 8.0.30

SET SQL_MODE = "NO_AUTO_VALUE_ON_ZERO";
START TRANSACTION;
SET time_zone = "+00:00";


/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!40101 SET NAMES utf8mb4 */;

--
-- Database: `sport_store`
--

-- --------------------------------------------------------

--
-- Table structure for table `brands`
--

CREATE TABLE `brands` (
  `id` bigint(20) NOT NULL,
  `name` varchar(100) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Dumping data for table `brands`
--

INSERT INTO `brands` (`id`, `name`) VALUES
(2, 'Adidas'),
(6, 'ADM'),
(23, 'ccc'),
(10, 'Không'),
(12, 'Không xxx'),
(5, 'Mizuno'),
(1, 'Nike'),
(3, 'Puma'),
(4, 'Yonex'),
(46, 'ZOCKER');

-- --------------------------------------------------------

--
-- Table structure for table `carts`
--

CREATE TABLE `carts` (
  `id` bigint(20) NOT NULL,
  `user_id` bigint(20) NOT NULL,
  `updated_at` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp()
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Dumping data for table `carts`
--

INSERT INTO `carts` (`id`, `user_id`, `updated_at`) VALUES
(1, 6, '2026-12-31 22:22:40'),
(2, 7, '2026-12-29 07:47:31'),
(3, 8, '2026-12-29 07:47:31'),
(4, 9, '2026-12-29 07:47:31'),
(5, 10, '2026-12-29 07:47:31'),
(6, 11, '2026-12-29 07:47:31'),
(7, 12, '2026-12-29 07:47:31'),
(8, 13, '2026-12-29 07:47:31'),
(9, 14, '2026-12-29 07:47:31'),
(10, 15, '2026-12-29 07:47:31'),
(11, 16, '2026-12-29 07:47:31'),
(12, 19, '2026-12-31 21:40:06');

-- --------------------------------------------------------

--
-- Table structure for table `cart_items`
--

CREATE TABLE `cart_items` (
  `id` bigint(20) NOT NULL,
  `cart_id` bigint(20) NOT NULL,
  `variant_id` bigint(20) NOT NULL,
  `quantity` int(11) NOT NULL CHECK (`quantity` > 0),
  `is_selected` tinyint(1) NOT NULL DEFAULT 1
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Dumping data for table `cart_items`
--

INSERT INTO `cart_items` (`id`, `cart_id`, `variant_id`, `quantity`, `is_selected`) VALUES
(3, 2, 2, 1, 1),
(4, 2, 8, 1, 1),
(5, 3, 3, 2, 1),
(6, 3, 9, 1, 1),
(7, 4, 4, 1, 1),
(8, 4, 10, 1, 1),
(9, 5, 5, 2, 1),
(10, 5, 11, 1, 1),
(11, 6, 6, 1, 1),
(12, 6, 12, 1, 1),
(13, 7, 7, 2, 1),
(14, 7, 13, 1, 1),
(15, 8, 8, 1, 1),
(16, 8, 14, 1, 1),
(17, 9, 9, 2, 1),
(18, 9, 15, 1, 1),
(19, 10, 10, 1, 1),
(20, 10, 16, 1, 1),
(21, 11, 11, 2, 1),
(22, 11, 17, 1, 1),
(33, 12, 2, 15, 0),
(34, 12, 15, 12, 1),
(36, 1, 4, 1, 1);

-- --------------------------------------------------------

--
-- Table structure for table `categories`
--

CREATE TABLE `categories` (
  `id` bigint(20) NOT NULL,
  `name` varchar(100) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Dumping data for table `categories`
--

INSERT INTO `categories` (`id`, `name`) VALUES
(1, 'Quần áo'),
(2, 'Giày'),
(3, 'Bóng'),
(4, 'Dụng cụ'),
(5, 'Phụ kiện');

-- --------------------------------------------------------

--
-- Table structure for table `customers`
--

CREATE TABLE `customers` (
  `id` bigint(20) NOT NULL,
  `user_id` bigint(20) DEFAULT NULL,
  `full_name` varchar(150) NOT NULL,
  `phone` varchar(20) NOT NULL,
  `address` text DEFAULT NULL,
  `membership_tier` enum('STANDARD','SILVER','GOLD') NOT NULL DEFAULT 'STANDARD',
  `total_spent` decimal(15,2) NOT NULL DEFAULT 0.00,
  `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
  `updated_at` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp()
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Dumping data for table `customers`
--

INSERT INTO `customers` (`id`, `user_id`, `full_name`, `phone`, `address`, `membership_tier`, `total_spent`, `created_at`, `updated_at`) VALUES
(1, 6, 'Buyer01', '0912000006', '12 Nguyễn Huệ, Quy Nhơn', 'GOLD', 5000000.00, '2026-02-02 02:00:00', '2027-01-01 05:15:07'),
(2, 7, 'Nguyễn Thị Lan', '0912000007', '45 Lê Lợi, Quy Nhơn', 'SILVER', 8590000.00, '2026-03-03 02:00:00', '2026-12-29 07:47:31'),
(3, 8, 'Trần Văn Minh', '0912000008', '18 Tây Sơn, Quy Nhơn', 'STANDARD', 6850000.00, '2026-04-04 02:00:00', '2026-12-29 07:47:31'),
(4, 9, 'Lê Thị Ngọc', '0912000009', '72 Trần Hưng Đạo, Quy Nhơn', 'SILVER', 3030000.00, '2026-05-05 02:00:00', '2026-12-29 07:47:31'),
(5, 10, 'Phạm Hoàng Long', '0912000010', '09 An Dương Vương, Quy Nhơn', 'STANDARD', 1980000.00, '2026-06-06 02:00:00', '2026-12-29 07:47:31'),
(6, 11, 'Võ Thị Mai', '0912000011', '33 Nguyễn Thái Học, Quy Nhơn', 'GOLD', 4230000.00, '2026-07-07 02:00:00', '2026-12-29 07:47:31'),
(7, 12, 'Đặng Quốc Anh', '0912000012', '21 Hoàng Văn Thụ, Quy Nhơn', 'STANDARD', 5280000.00, '2026-08-08 02:00:00', '2026-12-29 07:47:31'),
(8, 13, 'Bùi Thanh Hà', '0912000013', '88 Võ Lai, Quy Nhơn', 'SILVER', 1020000.00, '2026-09-09 02:00:00', '2026-12-29 07:47:31'),
(9, 14, 'Đỗ Minh Tâm', '0912000014', '16 Nguyễn Tất Thành, Quy Nhơn', 'STANDARD', 2330000.00, '2026-01-10 02:00:00', '2026-12-29 07:47:31'),
(10, 15, 'Huỳnh Gia Bảo', '0912000015', '51 Phan Bội Châu, Quy Nhơn', 'STANDARD', 6610000.00, '2026-02-11 02:00:00', '2026-12-29 07:47:31'),
(11, 16, 'Phan Thuỳ Dương', '0912000016', '27 Nguyễn Lữ, Quy Nhơn', 'GOLD', 5350000.00, '2026-03-12 02:00:00', '2026-12-29 07:47:31'),
(12, 19, 'Buyer02', '0912000026', NULL, 'STANDARD', 3696000.00, '2026-12-30 08:07:27', '2026-12-30 09:55:49'),
(13, NULL, 'A', '55456656', '4dfdd', 'STANDARD', 0.00, '2026-12-30 10:37:43', '2026-12-30 10:37:43');

-- --------------------------------------------------------

--
-- Table structure for table `favorite_products`
--

CREATE TABLE `favorite_products` (
  `user_id` bigint(20) NOT NULL,
  `product_id` bigint(20) NOT NULL,
  `created_at` timestamp(6) NOT NULL DEFAULT current_timestamp(6)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Dumping data for table `favorite_products`
--

INSERT INTO `favorite_products` (`user_id`, `product_id`, `created_at`) VALUES
(6, 2, '2026-12-30 07:59:21.652719'),
(7, 2, '2026-11-03 05:00:00.000000'),
(8, 3, '2026-11-04 05:00:00.000000'),
(8, 5, '2026-11-05 05:00:00.000000'),
(9, 4, '2026-11-06 05:00:00.000000'),
(10, 5, '2026-11-07 05:00:00.000000'),
(10, 7, '2026-11-08 05:00:00.000000'),
(11, 6, '2026-11-09 05:00:00.000000'),
(12, 7, '2026-11-10 05:00:00.000000'),
(12, 9, '2026-11-11 05:00:00.000000'),
(13, 8, '2026-11-12 05:00:00.000000'),
(14, 9, '2026-11-13 05:00:00.000000'),
(14, 11, '2026-11-14 05:00:00.000000'),
(15, 10, '2026-11-15 05:00:00.000000'),
(16, 1, '2026-11-17 05:00:00.000000'),
(16, 11, '2026-11-16 05:00:00.000000');

-- --------------------------------------------------------

--
-- Table structure for table `inventory`
--

CREATE TABLE `inventory` (
  `id` bigint(20) NOT NULL,
  `variant_id` bigint(20) NOT NULL,
  `quantity` int(11) NOT NULL DEFAULT 0 CHECK (`quantity` >= 0),
  `min_stock_threshold` int(11) NOT NULL DEFAULT 5,
  `updated_at` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp()
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Dumping data for table `inventory`
--

INSERT INTO `inventory` (`id`, `variant_id`, `quantity`, `min_stock_threshold`, `updated_at`) VALUES
(1, 1, 52, 5, '2026-12-29 07:47:31'),
(2, 2, 19, 5, '2026-12-29 07:47:31'),
(3, 3, 13, 5, '2026-12-29 07:47:31'),
(4, 4, 59, 5, '2026-12-29 07:47:31'),
(5, 5, 29, 5, '2026-12-29 07:47:31'),
(6, 6, 27, 5, '2026-12-29 07:47:31'),
(7, 7, 26, 5, '2026-12-29 07:47:31'),
(8, 8, 20, 5, '2026-12-29 07:47:31'),
(9, 9, 59, 5, '2026-12-29 07:47:31'),
(10, 10, 18, 5, '2026-12-29 07:47:31'),
(11, 11, 55, 5, '2026-12-29 07:47:31'),
(12, 12, 59, 5, '2026-12-29 07:47:31'),
(13, 13, 46, 5, '2026-12-29 07:47:31'),
(14, 14, 17, 5, '2026-12-29 07:47:31'),
(15, 15, 49, 5, '2026-12-29 07:47:31'),
(16, 16, 39, 5, '2026-12-29 07:47:31'),
(17, 17, 14, 5, '2026-12-29 07:47:31'),
(18, 18, 13, 5, '2026-12-29 07:47:31'),
(19, 19, 17, 5, '2026-12-29 07:47:31'),
(20, 20, 25, 5, '2026-12-29 07:47:31'),
(21, 21, 26, 5, '2026-12-29 07:47:31'),
(22, 22, 44, 5, '2026-12-29 07:47:31'),
(23, 23, 50, 5, '2026-12-29 07:47:31'),
(24, 24, 13, 5, '2026-12-29 07:47:31'),
(25, 25, 117, 5, '2027-01-01 03:55:56'),
(26, 26, 94, 5, '2026-12-30 07:21:15'),
(27, 27, 32, 5, '2026-12-30 07:24:04'),
(28, 28, 5, 5, '2026-12-30 07:46:08'),
(29, 29, 332, 5, '2026-12-30 08:14:05'),
(30, 30, 1, 5, '2026-12-30 08:19:19'),
(31, 31, 12, 5, '2026-12-30 08:53:17'),
(32, 32, 13, 5, '2026-12-30 08:53:17'),
(33, 33, 22, 5, '2026-12-30 08:53:17'),
(34, 34, 991, 5, '2027-01-01 05:14:35'),
(35, 35, 40, 5, '2027-01-01 04:09:05'),
(36, 36, 8, 5, '2027-01-01 04:40:03');

-- --------------------------------------------------------

--
-- Table structure for table `inventory_imports`
--

CREATE TABLE `inventory_imports` (
  `id` bigint(20) NOT NULL,
  `import_code` varchar(30) NOT NULL,
  `supplier_name` varchar(200) NOT NULL,
  `supplier` varchar(200) NOT NULL,
  `created_by` bigint(20) NOT NULL,
  `total_cost` decimal(15,2) NOT NULL DEFAULT 0.00,
  `note` text DEFAULT NULL,
  `idempotency_key` varchar(100) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL DEFAULT current_timestamp(6),
  `imported_at` timestamp NOT NULL DEFAULT current_timestamp(),
  `supplier_id` bigint(20) DEFAULT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Dumping data for table `inventory_imports`
--

INSERT INTO `inventory_imports` (`id`, `import_code`, `supplier_name`, `supplier`, `created_by`, `total_cost`, `note`, `idempotency_key`, `created_at`, `imported_at`, `supplier_id`) VALUES
(1, 'IMP-2026-1001', 'Công ty Thể thao Việt', 'Công ty Thể thao Việt', 2, 12500000.00, 'Nhập hàng tháng 10', 'IMPKEY-1001', '2026-10-01 08:30:00.000000', '2026-10-01 01:30:00', 1),
(2, 'IMP-2026-1101', 'Nhà phân phối SportHub', 'Nhà phân phối SportHub', 3, 9800000.00, 'Nhập hàng tháng 11', 'IMPKEY-1101', '2026-11-01 09:15:00.000000', '2026-11-01 02:15:00', 2),
(3, 'IMP-2026-1201', 'Công ty Thiết bị Minh Phát', 'Công ty Thiết bị Minh Phát', 4, 14300000.00, 'Nhập hàng tháng 12', 'IMPKEY-1201', '2026-12-01 10:00:00.000000', '2026-12-01 03:00:00', 3),
(4, 'IMP-1798530703897-51B6', 'Công ty Thể thao Việt', 'Công ty Thể thao Việt', 1, 40000000.00, '1', 'IMP-1798530576041-to82n2', '2026-12-29 07:51:43.000000', '2026-12-29 07:51:43', 1),
(5, 'IMP-1798530717995-8752', 'Công ty Thể thao Việt', 'Công ty Thể thao Việt', 1, 0.00, 'd', 'IMP-1798530703995-gmmuzq', '2026-12-29 07:51:58.000000', '2026-12-29 07:51:58', 1),
(6, 'IMP-1798627221982-DFC4', 'Nguyễn Ly', 'Nguyễn Ly', 1, 200000.00, 'fghfgh', 'IMP-1798627172822-vmjq3e', '2026-12-30 10:40:22.000000', '2026-12-30 10:40:22', 4),
(7, 'IMP-1798630105345-F769', 'Nhà phân phối SportHub', 'Nhà phân phối SportHub', 1, 200000.00, NULL, 'IMP-1798630091889-j8806t', '2026-12-30 11:28:25.000000', '2026-12-30 11:28:25', 2),
(8, 'IMP-1798775673556-204A', 'Công ty Thiết bị Minh Phát', 'Công ty Thiết bị Minh Phát', 1, 5550000.00, NULL, 'IMP-1798775662619-fk938p', '2027-01-01 03:54:33.000000', '2027-01-01 03:54:33', 3),
(9, 'IMP-1798775756205-7BB8', 'Công ty Thể thao Việt', 'Công ty Thể thao Việt', 1, 370000.00, NULL, 'IMP-1798775673597-4dbqms', '2027-01-01 03:55:56.000000', '2027-01-01 03:55:56', 1),
(10, 'IMP-1798776003960-9A09', 'Nguyễn Ly', 'Nguyễn Ly', 1, 600000.00, NULL, 'IMP-1798775969085-qjbkh4', '2027-01-01 04:00:03.000000', '2027-01-01 04:00:04', 4),
(11, 'IMP-1798776255694-3DB2', 'Nguyễn Ly', 'Nguyễn Ly', 1, 200000.00, NULL, 'IMP-1798776044028-apsqhg', '2027-01-01 04:04:15.000000', '2027-01-01 04:04:15', 4),
(12, 'IMP-1798776293669-8305', 'Nguyễn Ly', 'Nguyễn Ly', 1, 200000.00, NULL, 'IMP-1798776255718-p3buyf', '2027-01-01 04:04:53.000000', '2027-01-01 04:04:53', 4),
(13, 'IMP-1798776314962-DCD1', 'Nguyễn Ly', 'Nguyễn Ly', 1, 2400000.00, NULL, 'IMP-1798776304317-kjlw9c', '2027-01-01 04:05:14.000000', '2027-01-01 04:05:14', 4),
(14, 'IMP-1798776516871-F247', 'Nguyễn Ly', 'Nguyễn Ly', 1, 2400000.00, NULL, 'IMP-1798776505907-rwon2e', '2027-01-01 04:08:36.000000', '2027-01-01 04:08:36', 4),
(15, 'IMP-1798776526829-7533', 'Nguyễn Ly', 'Nguyễn Ly', 1, 200000.00, NULL, 'IMP-1798776520643-425m1q', '2027-01-01 04:08:46.000000', '2027-01-01 04:08:46', 4),
(16, 'IMP-1798776545216-122F', 'Nguyễn Ly', 'Nguyễn Ly', 1, 2000000.00, NULL, 'IMP-1798776530219-zlomhb', '2027-01-01 04:09:05.000000', '2027-01-01 04:09:05', 4);

-- --------------------------------------------------------

--
-- Table structure for table `inventory_import_items`
--

CREATE TABLE `inventory_import_items` (
  `id` bigint(20) NOT NULL,
  `import_id` bigint(20) NOT NULL,
  `variant_id` bigint(20) NOT NULL,
  `quantity_added` int(11) NOT NULL CHECK (`quantity_added` > 0),
  `quantity` int(11) NOT NULL,
  `unit_cost` decimal(15,2) NOT NULL,
  `subtotal` decimal(15,2) GENERATED ALWAYS AS (`quantity_added` * `unit_cost`) STORED
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Dumping data for table `inventory_import_items`
--

INSERT INTO `inventory_import_items` (`id`, `import_id`, `variant_id`, `quantity_added`, `quantity`, `unit_cost`) VALUES
(1, 1, 1, 20, 20, 400000.00),
(2, 1, 3, 12, 12, 1200000.00),
(3, 1, 5, 25, 25, 300000.00),
(4, 2, 7, 10, 10, 1450000.00),
(5, 2, 9, 15, 15, 1650000.00),
(6, 2, 11, 20, 20, 90000.00),
(7, 3, 13, 14, 14, 1700000.00),
(8, 3, 15, 30, 30, 350000.00),
(9, 3, 17, 12, 12, 1850000.00),
(10, 4, 25, 100, 100, 400000.00),
(11, 5, 25, 1, 1, 0.00),
(12, 6, 35, 1, 1, 200000.00),
(13, 7, 34, 1, 1, 200000.00),
(14, 8, 25, 15, 15, 370000.00),
(15, 9, 25, 1, 1, 370000.00),
(16, 10, 35, 3, 3, 200000.00),
(17, 11, 35, 1, 1, 200000.00),
(18, 12, 35, 1, 1, 200000.00),
(19, 13, 35, 12, 12, 200000.00),
(20, 14, 35, 12, 12, 200000.00),
(21, 15, 35, 1, 1, 200000.00),
(22, 16, 35, 10, 10, 200000.00);

-- --------------------------------------------------------

--
-- Table structure for table `multi_inventory_item`
--

CREATE TABLE `multi_inventory_item` (
  `inventory_item_id` varchar(255) NOT NULL,
  `quantity_amount` decimal(38,2) DEFAULT NULL,
  `quantity_metric` tinyint(4) DEFAULT NULL,
  `product_product_id` varchar(255) DEFAULT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- --------------------------------------------------------

--
-- Table structure for table `orders`
--

CREATE TABLE `orders` (
  `id` bigint(20) NOT NULL,
  `order_code` varchar(30) NOT NULL,
  `channel` enum('ONLINE','POS') NOT NULL,
  `customer_id` bigint(20) DEFAULT NULL,
  `seller_id` bigint(20) DEFAULT NULL,
  `recipient_name` varchar(150) NOT NULL,
  `recipient_phone` varchar(20) NOT NULL,
  `recipient_email` varchar(150) DEFAULT NULL,
  `shipping_address` text DEFAULT NULL,
  `note` text DEFAULT NULL,
  `payment_method` enum('COD','CASH','TRANSFER') NOT NULL,
  `payment_status` enum('UNPAID','PAID') NOT NULL DEFAULT 'UNPAID',
  `sepay_invoice` varchar(32) DEFAULT NULL,
  `sepay_transaction_id` varchar(80) DEFAULT NULL,
  `stock_deducted_at_checkout` tinyint(1) NOT NULL DEFAULT 0,
  `status` enum('PENDING','CONFIRMED','COMPLETED','CANCELLED') NOT NULL DEFAULT 'PENDING',
  `subtotal_amount` decimal(15,2) NOT NULL,
  `discount_amount` decimal(15,2) NOT NULL DEFAULT 0.00,
  `total_amount` decimal(15,2) NOT NULL,
  `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
  `updated_at` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp()
) ;

--
-- Dumping data for table `orders`
--

INSERT INTO `orders` (`id`, `order_code`, `channel`, `customer_id`, `seller_id`, `recipient_name`, `recipient_phone`, `recipient_email`, `shipping_address`, `note`, `payment_method`, `payment_status`, `sepay_invoice`, `sepay_transaction_id`, `stock_deducted_at_checkout`, `status`, `subtotal_amount`, `discount_amount`, `total_amount`, `created_at`, `updated_at`) VALUES
(1, 'SP-1003-0001', 'POS', 1, 2, 'Ngô Quốc Trung', '0912000006', 'buyer@example.com', '12 Nguyễn Huệ, Quy Nhơn', 'Đơn tháng 10', 'CASH', 'PAID', NULL, NULL, 1, 'COMPLETED', 1040000.00, 50000.00, 990000.00, '2026-10-03 03:30:00', '2026-12-29 07:47:31'),
(2, 'SP-1008-0002', 'ONLINE', 2, 3, 'Nguyễn Thị Lan', '0912000007', 'customer01@example.com', '45 Lê Lợi, Quy Nhơn', 'Đơn tháng 10', 'COD', 'PAID', NULL, NULL, 1, 'COMPLETED', 5850000.00, 0.00, 5850000.00, '2026-10-08 03:30:00', '2026-12-29 07:47:31'),
(3, 'SP-1014-0003', 'ONLINE', 3, 4, 'Trần Văn Minh', '0912000008', 'customer02@example.com', '18 Tây Sơn, Quy Nhơn', 'Đơn tháng 10', 'TRANSFER', 'PAID', 'INV000003', 'TXN00000003', 1, 'COMPLETED', 1000000.00, 0.00, 1000000.00, '2026-10-14 03:30:00', '2026-12-29 07:47:31'),
(4, 'SP-1019-0004', 'POS', 4, 5, 'Lê Thị Ngọc', '0912000009', 'customer03@example.com', '72 Trần Hưng Đạo, Quy Nhơn', 'Đơn tháng 10', 'CASH', 'PAID', NULL, NULL, 1, 'COMPLETED', 2030000.00, 0.00, 2030000.00, '2026-10-19 03:30:00', '2026-12-29 07:47:31'),
(5, 'SP-1025-0005', 'ONLINE', 5, 2, 'Phạm Hoàng Long', '0912000010', 'customer04@example.com', '09 An Dương Vương, Quy Nhơn', 'Đơn tháng 10', 'TRANSFER', 'PAID', 'INV000005', 'TXN00000005', 0, 'PENDING', 2600000.00, 0.00, 2600000.00, '2026-10-25 03:30:00', '2026-12-29 07:47:31'),
(6, 'SP-1029-0006', 'ONLINE', 6, 3, 'Võ Thị Mai', '0912000011', 'customer05@example.com', '33 Nguyễn Thái Học, Quy Nhơn', 'Đơn tháng 10', 'COD', 'PAID', NULL, NULL, 1, 'COMPLETED', 1680000.00, 50000.00, 1630000.00, '2026-10-29 03:30:00', '2026-12-29 07:47:31'),
(7, 'SP-1102-0007', 'POS', 7, 4, 'Đặng Quốc Anh', '0912000012', 'customer06@example.com', '21 Hoàng Văn Thụ, Quy Nhơn', 'Đơn tháng 11', 'CASH', 'PAID', NULL, NULL, 1, 'COMPLETED', 3600000.00, 0.00, 3600000.00, '2026-11-02 03:30:00', '2026-12-29 07:47:31'),
(8, 'SP-1106-0008', 'ONLINE', 8, 5, 'Bùi Thanh Hà', '0912000013', 'customer07@example.com', '88 Võ Lai, Quy Nhơn', 'Đơn tháng 11', 'COD', 'PAID', NULL, NULL, 1, 'COMPLETED', 1020000.00, 0.00, 1020000.00, '2026-11-06 03:30:00', '2026-12-29 07:47:31'),
(9, 'SP-1111-0009', 'ONLINE', 9, 2, 'Đỗ Minh Tâm', '0912000014', 'customer08@example.com', '16 Nguyễn Tất Thành, Quy Nhơn', 'Đơn tháng 11', 'TRANSFER', 'PAID', 'INV000009', 'TXN00000009', 1, 'COMPLETED', 1310000.00, 0.00, 1310000.00, '2026-11-11 03:30:00', '2026-12-29 07:47:31'),
(10, 'SP-1115-0010', 'POS', 10, 3, 'Huỳnh Gia Bảo', '0912000015', 'customer09@example.com', '51 Phan Bội Châu, Quy Nhơn', 'Đơn tháng 11', 'CASH', 'PAID', NULL, NULL, 1, 'COMPLETED', 5350000.00, 0.00, 5350000.00, '2026-11-15 03:30:00', '2026-12-29 07:47:31'),
(11, 'SP-1120-0011', 'ONLINE', 11, 4, 'Phan Thuỳ Dương', '0912000016', 'customer10@example.com', '27 Nguyễn Lữ, Quy Nhơn', 'Đơn tháng 11', 'TRANSFER', 'PAID', 'INV000011', 'TXN00000011', 0, 'CANCELLED', 1970000.00, 50000.00, 1920000.00, '2026-11-20 03:30:00', '2026-12-29 07:47:31'),
(12, 'SP-1126-0012', 'ONLINE', 1, 5, 'Ngô Quốc Trung', '0912000006', 'buyer@example.com', '12 Nguyễn Huệ, Quy Nhơn', 'Đơn tháng 11', 'COD', 'PAID', NULL, NULL, 1, 'COMPLETED', 1700000.00, 0.00, 1700000.00, '2026-11-26 03:30:00', '2026-12-29 07:47:31'),
(13, 'SP-1201-0013', 'POS', 2, 2, 'Nguyễn Thị Lan', '0912000007', 'customer01@example.com', '45 Lê Lợi, Quy Nhơn', 'Đơn tháng 12', 'CASH', 'PAID', NULL, NULL, 1, 'COMPLETED', 1040000.00, 0.00, 1040000.00, '2026-12-01 03:30:00', '2026-12-29 07:47:31'),
(14, 'SP-1204-0014', 'ONLINE', 3, 3, 'Trần Văn Minh', '0912000008', 'customer02@example.com', '18 Tây Sơn, Quy Nhơn', 'Đơn tháng 12', 'COD', 'PAID', NULL, NULL, 1, 'COMPLETED', 5850000.00, 0.00, 5850000.00, '2026-12-04 03:30:00', '2026-12-29 07:47:31'),
(15, 'SP-1208-0015', 'ONLINE', 4, 4, 'Lê Thị Ngọc', '0912000009', 'customer03@example.com', '72 Trần Hưng Đạo, Quy Nhơn', 'Đơn tháng 12', 'TRANSFER', 'PAID', 'INV000015', 'TXN00000015', 1, 'COMPLETED', 1000000.00, 0.00, 1000000.00, '2026-12-08 03:30:00', '2026-12-29 07:47:31'),
(16, 'SP-1211-0016', 'POS', 5, 5, 'Phạm Hoàng Long', '0912000010', 'customer04@example.com', '09 An Dương Vương, Quy Nhơn', 'Đơn tháng 12', 'CASH', 'PAID', NULL, NULL, 1, 'COMPLETED', 2030000.00, 50000.00, 1980000.00, '2026-12-11 03:30:00', '2026-12-29 07:47:31'),
(17, 'SP-1214-0017', 'ONLINE', 6, 2, 'Võ Thị Mai', '0912000011', 'customer05@example.com', '33 Nguyễn Thái Học, Quy Nhơn', 'Đơn tháng 12', 'TRANSFER', 'PAID', 'INV000017', 'TXN00000017', 1, 'COMPLETED', 2600000.00, 0.00, 2600000.00, '2026-12-14 03:30:00', '2026-12-29 07:47:31'),
(18, 'SP-1217-0018', 'ONLINE', 7, 3, 'Đặng Quốc Anh', '0912000012', 'customer06@example.com', '21 Hoàng Văn Thụ, Quy Nhơn', 'Đơn tháng 12', 'COD', 'PAID', NULL, NULL, 1, 'COMPLETED', 1680000.00, 0.00, 1680000.00, '2026-12-17 03:30:00', '2026-12-29 07:47:31'),
(19, 'SP-1220-0019', 'POS', 8, 4, 'Bùi Thanh Hà', '0912000013', 'customer07@example.com', '88 Võ Lai, Quy Nhơn', 'Đơn tháng 12', 'CASH', 'PAID', NULL, NULL, 0, 'PENDING', 3600000.00, 0.00, 3600000.00, '2026-12-20 03:30:00', '2026-12-29 07:47:31'),
(20, 'SP-1222-0020', 'ONLINE', 9, 5, 'Đỗ Minh Tâm', '0912000014', 'customer08@example.com', '16 Nguyễn Tất Thành, Quy Nhơn', 'Đơn tháng 12', 'COD', 'PAID', NULL, NULL, 1, 'COMPLETED', 1020000.00, 0.00, 1020000.00, '2026-12-22 03:30:00', '2026-12-29 07:47:31'),
(21, 'SP-1224-0021', 'ONLINE', 10, 2, 'Huỳnh Gia Bảo', '0912000015', 'customer09@example.com', '51 Phan Bội Châu, Quy Nhơn', 'Đơn tháng 12', 'TRANSFER', 'PAID', 'INV000021', 'TXN00000021', 1, 'COMPLETED', 1310000.00, 50000.00, 1260000.00, '2026-12-24 03:30:00', '2026-12-29 07:47:31'),
(22, 'SP-1226-0022', 'POS', 11, 3, 'Phan Thuỳ Dương', '0912000016', 'customer10@example.com', '27 Nguyễn Lữ, Quy Nhơn', 'Đơn tháng 12', 'CASH', 'PAID', NULL, NULL, 1, 'COMPLETED', 5350000.00, 0.00, 5350000.00, '2026-12-26 03:30:00', '2026-12-29 07:47:31'),
(23, 'SP-1227-0023', 'ONLINE', 1, 4, 'Ngô Quốc Trung', '0912000006', 'buyer@example.com', '12 Nguyễn Huệ, Quy Nhơn', 'Đơn tháng 12', 'TRANSFER', 'PAID', 'INV000023', 'TXN00000023', 0, 'CANCELLED', 1970000.00, 0.00, 1970000.00, '2026-12-27 03:30:00', '2026-12-29 07:47:31'),
(24, 'SP-1228-0024', 'ONLINE', 2, 5, 'Nguyễn Thị Lan', '0912000007', 'customer01@example.com', '45 Lê Lợi, Quy Nhơn', 'Đơn tháng 12', 'COD', 'PAID', NULL, NULL, 1, 'COMPLETED', 1700000.00, 0.00, 1700000.00, '2026-12-28 03:30:00', '2026-12-29 07:47:31'),
(25, 'ON-1c1b305860333f0fb9c4da5a00', 'ONLINE', 1, 2, 'Ngô Quốc Trung', '0912000006', 'buyer@example.com', 'c', NULL, 'COD', 'UNPAID', NULL, NULL, 1, 'PENDING', 266000.00, 0.00, 266000.00, '2026-12-30 00:18:42', '2026-12-30 00:18:42'),
(26, 'ON-b32c259f1dc43c23b6e91b2b1f', 'ONLINE', 1, 2, 'Ngô Quốc Trung', '0912000006', 'buyer@example.com', 'f', 'd', 'COD', 'UNPAID', NULL, NULL, 1, 'CONFIRMED', 880000.00, 0.00, 880000.00, '2026-12-30 00:21:15', '2026-12-30 00:28:01'),
(27, 'ON-923bfd2c7da83b2d91d30f0111', 'ONLINE', 1, 2, 'Buyer01', '0912000006', 'buyer@example.com', 't', 't', 'COD', 'UNPAID', NULL, NULL, 1, 'CONFIRMED', 23000.00, 0.00, 23000.00, '2026-12-30 00:24:04', '2026-12-30 00:27:56'),
(28, 'ON-a2631204ee8f30099fc2dbf7fd', 'ONLINE', 1, 18, 'Buyer01', '0912000006', 'buyer@example.com', 'x', NULL, 'COD', 'UNPAID', NULL, NULL, 1, 'CONFIRMED', 79000.00, 0.00, 79000.00, '2026-12-30 00:38:08', '2026-12-30 00:51:02'),
(29, 'POS-6C92C2FD744B299E6605E27A', 'POS', NULL, 18, 'Khách lẻ', '', NULL, NULL, NULL, 'CASH', 'PAID', NULL, NULL, 0, 'COMPLETED', 158000.00, 0.00, 158000.00, '2026-12-30 00:42:49', '2026-12-30 00:42:49'),
(30, 'POS-4144106B3694217A5F2FC7B9', 'POS', NULL, 18, 'Khách lẻ', '', NULL, NULL, NULL, 'CASH', 'PAID', NULL, NULL, 0, 'COMPLETED', 158000.00, 0.00, 158000.00, '2026-12-30 00:45:34', '2026-12-30 00:45:34'),
(31, 'POS-C6CB4BB0CF6A239008A0F740', 'POS', NULL, 18, 'Khách lẻ', '', NULL, NULL, NULL, 'CASH', 'PAID', NULL, NULL, 0, 'COMPLETED', 790000.00, 0.00, 790000.00, '2026-12-30 00:46:08', '2026-12-30 00:46:08'),
(32, 'POS-0C0780D8A37F81DD41714913', 'POS', NULL, 18, 'Khách lẻ', '', NULL, NULL, NULL, 'CASH', 'PAID', NULL, NULL, 0, 'COMPLETED', 7900000.00, 0.00, 7900000.00, '2026-12-30 00:54:52', '2026-12-30 00:54:52'),
(33, 'ON-0e3778f8c0e83c239a6b0b8ba5', 'ONLINE', 12, 18, 'Buyer02', '0912000026', 'buyer02@example.com', 'c', NULL, 'COD', 'PAID', NULL, NULL, 1, 'COMPLETED', 948000.00, 0.00, 948000.00, '2026-12-30 01:08:04', '2026-12-30 02:55:49'),
(34, 'ON-b39f47cda6be3b2d8e752ce865', 'ONLINE', 12, 18, 'Buyer02', '0912000026', 'buyer02@example.com', 'c', NULL, 'COD', 'UNPAID', NULL, NULL, 1, 'CANCELLED', 1738000.00, 0.00, 1738000.00, '2026-12-30 01:10:31', '2026-12-30 01:14:05'),
(35, 'ON-5092d465893c30dc97ae196cac', 'ONLINE', 12, 18, 'Buyer02', '0912000026', 'buyer02@example.com', 'ccaaaaa', NULL, 'COD', 'PAID', NULL, NULL, 1, 'COMPLETED', 2748000.00, 0.00, 2748000.00, '2026-12-30 01:18:10', '2026-12-30 01:24:45'),
(36, 'POS-C102110232BB2B563BD3C707', 'POS', NULL, 18, 'Khách lẻ', '', NULL, NULL, NULL, 'CASH', 'PAID', NULL, NULL, 0, 'COMPLETED', 19923000.00, 0.00, 19923000.00, '2026-12-30 01:19:19', '2026-12-30 01:19:19'),
(37, 'ON-e1ff3e66a88532039797380679', 'ONLINE', 12, 18, 'Buyer02', '0912000026', 'buyer02@example.com', 'v', NULL, 'COD', 'UNPAID', NULL, NULL, 1, 'CONFIRMED', 6867000.00, 0.00, 6867000.00, '2026-12-31 21:40:03', '2026-12-31 22:15:12'),
(38, 'ON-4a7106a331b63da186253cb2dc', 'ONLINE', 1, 18, 'Buyer01', '0912000006', 'buyer@example.com', 'fff', NULL, 'COD', 'PAID', NULL, NULL, 1, 'COMPLETED', 2310000.00, 0.00, 2310000.00, '2026-12-31 22:14:35', '2026-12-31 22:15:07');

--
-- Triggers `orders`
--
DELIMITER $$
CREATE TRIGGER `orders_require_payment_before_insert` BEFORE INSERT ON `orders` FOR EACH ROW BEGIN
  IF NEW.channel = 'ONLINE' AND NEW.status = 'COMPLETED' AND NEW.payment_status <> 'PAID' THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Online orders must be paid before completion';
  END IF;
END
$$
DELIMITER ;
DELIMITER $$
CREATE TRIGGER `orders_require_payment_before_update` BEFORE UPDATE ON `orders` FOR EACH ROW BEGIN
  IF NEW.channel = 'ONLINE' AND NEW.status = 'COMPLETED' AND NEW.payment_status <> 'PAID'
     AND (OLD.channel <> NEW.channel OR OLD.status <> NEW.status OR OLD.payment_status <> NEW.payment_status) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Online orders must be paid before completion';
  END IF;
END
$$
DELIMITER ;

-- --------------------------------------------------------

--
-- Table structure for table `order_items`
--

CREATE TABLE `order_items` (
  `id` bigint(20) NOT NULL,
  `order_id` bigint(20) NOT NULL,
  `variant_id` bigint(20) NOT NULL,
  `product_name_snapshot` varchar(200) NOT NULL,
  `size_label_snapshot` varchar(30) NOT NULL,
  `quantity` int(11) NOT NULL CHECK (`quantity` > 0),
  `unit_price` decimal(15,2) NOT NULL,
  `line_total` decimal(15,2) GENERATED ALWAYS AS (`quantity` * `unit_price`) STORED,
  `base_price_snapshot` decimal(15,2) DEFAULT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Dumping data for table `order_items`
--

INSERT INTO `order_items` (`id`, `order_id`, `variant_id`, `product_name_snapshot`, `size_label_snapshot`, `quantity`, `unit_price`, `base_price_snapshot`) VALUES
(1, 1, 1, 'Áo đấu bóng đá Nike Dri-FIT', 'M', 1, 650000.00, NULL),
(2, 1, 8, 'Quần short thể thao Nike', 'L', 1, 390000.00, NULL),
(3, 2, 3, 'Giày đá bóng Adidas Predator', '40', 2, 1850000.00, NULL),
(4, 2, 10, 'Vợt cầu lông Yonex Astrox', 'PRO', 1, 2150000.00, NULL),
(5, 3, 5, 'Bóng đá Puma Orbita', 'STD', 1, 520000.00, NULL),
(6, 3, 12, 'Ống cầu lông Yonex AS-30', 'PRO', 1, 480000.00, NULL),
(7, 4, 7, 'Quần short thể thao Nike', 'M', 2, 390000.00, NULL),
(8, 4, 14, 'Giày chạy bộ Adidas Runfalcon', '42', 1, 1250000.00, NULL),
(9, 5, 9, 'Vợt cầu lông Yonex Astrox', 'STD', 1, 2150000.00, NULL),
(10, 5, 16, 'Áo chạy bộ Puma Active', 'L', 1, 450000.00, NULL),
(11, 6, 11, 'Ống cầu lông Yonex AS-30', 'STD', 2, 480000.00, NULL),
(12, 6, 18, 'Bóng rổ Nike Elite', 'PRO', 1, 720000.00, NULL),
(13, 7, 13, 'Giày chạy bộ Adidas Runfalcon', '40', 1, 1250000.00, NULL),
(14, 7, 20, 'Giày bóng rổ Mizuno Wave', '42', 1, 2350000.00, NULL),
(15, 8, 15, 'Áo chạy bộ Puma Active', 'M', 2, 450000.00, NULL),
(16, 8, 22, 'Tất thể thao Adidas', 'PRO', 1, 120000.00, NULL),
(17, 9, 17, 'Bóng rổ Nike Elite', 'STD', 1, 720000.00, NULL),
(18, 9, 24, 'Balo thể thao Puma', 'PRO', 1, 590000.00, NULL),
(19, 10, 19, 'Giày bóng rổ Mizuno Wave', '40', 2, 2350000.00, NULL),
(20, 10, 2, 'Áo đấu bóng đá Nike Dri-FIT', 'L', 1, 650000.00, NULL),
(21, 11, 21, 'Tất thể thao Adidas', 'STD', 1, 120000.00, NULL),
(22, 11, 4, 'Giày đá bóng Adidas Predator', '42', 1, 1850000.00, NULL),
(23, 12, 23, 'Balo thể thao Puma', 'STD', 2, 590000.00, NULL),
(24, 12, 6, 'Bóng đá Puma Orbita', 'PRO', 1, 520000.00, NULL),
(25, 13, 1, 'Áo đấu bóng đá Nike Dri-FIT', 'M', 1, 650000.00, NULL),
(26, 13, 8, 'Quần short thể thao Nike', 'L', 1, 390000.00, NULL),
(27, 14, 3, 'Giày đá bóng Adidas Predator', '40', 2, 1850000.00, NULL),
(28, 14, 10, 'Vợt cầu lông Yonex Astrox', 'PRO', 1, 2150000.00, NULL),
(29, 15, 5, 'Bóng đá Puma Orbita', 'STD', 1, 520000.00, NULL),
(30, 15, 12, 'Ống cầu lông Yonex AS-30', 'PRO', 1, 480000.00, NULL),
(31, 16, 7, 'Quần short thể thao Nike', 'M', 2, 390000.00, NULL),
(32, 16, 14, 'Giày chạy bộ Adidas Runfalcon', '42', 1, 1250000.00, NULL),
(33, 17, 9, 'Vợt cầu lông Yonex Astrox', 'STD', 1, 2150000.00, NULL),
(34, 17, 16, 'Áo chạy bộ Puma Active', 'L', 1, 450000.00, NULL),
(35, 18, 11, 'Ống cầu lông Yonex AS-30', 'STD', 2, 480000.00, NULL),
(36, 18, 18, 'Bóng rổ Nike Elite', 'PRO', 1, 720000.00, NULL),
(37, 19, 13, 'Giày chạy bộ Adidas Runfalcon', '40', 1, 1250000.00, NULL),
(38, 19, 20, 'Giày bóng rổ Mizuno Wave', '42', 1, 2350000.00, NULL),
(39, 20, 15, 'Áo chạy bộ Puma Active', 'M', 2, 450000.00, NULL),
(40, 20, 22, 'Tất thể thao Adidas', 'PRO', 1, 120000.00, NULL),
(41, 21, 17, 'Bóng rổ Nike Elite', 'STD', 1, 720000.00, NULL),
(42, 21, 24, 'Balo thể thao Puma', 'PRO', 1, 590000.00, NULL),
(43, 22, 19, 'Giày bóng rổ Mizuno Wave', '40', 2, 2350000.00, NULL),
(44, 22, 2, 'Áo đấu bóng đá Nike Dri-FIT', 'L', 1, 650000.00, NULL),
(45, 23, 21, 'Tất thể thao Adidas', 'STD', 1, 120000.00, NULL),
(46, 23, 4, 'Giày đá bóng Adidas Predator', '42', 1, 1850000.00, NULL),
(47, 24, 23, 'Balo thể thao Puma', 'STD', 2, 590000.00, NULL),
(48, 24, 6, 'Bóng đá Puma Orbita', 'PRO', 1, 520000.00, NULL),
(49, 25, 27, 'Cầu lông', 'M 42', 2, 23000.00, NULL),
(50, 25, 26, 'Áo bóng đá số 12', '40', 1, 220000.00, NULL),
(51, 26, 26, 'Áo bóng đá số 12', '40', 4, 220000.00, NULL),
(52, 27, 27, 'Cầu lông', 'M 42', 1, 23000.00, NULL),
(53, 28, 28, 'Cầu lông cao cấp', 'M 42', 1, 79000.00, NULL),
(54, 29, 28, 'Cầu lông cao cấp', 'M 42', 2, 79000.00, NULL),
(55, 30, 28, 'Cầu lông cao cấp', 'M 42', 2, 79000.00, NULL),
(56, 31, 28, 'Cầu lông cao cấp', 'M 42', 10, 79000.00, NULL),
(57, 32, 29, 'AÁo mưa', 'M 42', 100, 79000.00, NULL),
(58, 33, 29, 'AÁo mưa', 'M 42', 12, 79000.00, NULL),
(59, 34, 29, 'AÁo mưa', 'M 42', 22, 79000.00, NULL),
(60, 35, 30, 'AÁo đấu', 'M 42', 12, 229000.00, NULL),
(61, 36, 30, 'AÁo đấu', 'M 42', 87, 229000.00, NULL),
(62, 37, 36, 'gdgdjsjs', 'L', 12, 572250.00, 545000.00),
(63, 38, 34, 'XXX', 'L', 10, 231000.00, 200000.00);

-- --------------------------------------------------------

--
-- Table structure for table `order_support_messages`
--

CREATE TABLE `order_support_messages` (
  `id` bigint(20) NOT NULL,
  `order_id` bigint(20) NOT NULL,
  `sender_id` bigint(20) DEFAULT NULL,
  `from_staff` tinyint(1) NOT NULL,
  `content` varchar(1000) NOT NULL,
  `created_at` timestamp(6) NOT NULL DEFAULT current_timestamp(6)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Dumping data for table `order_support_messages`
--

INSERT INTO `order_support_messages` (`id`, `order_id`, `sender_id`, `from_staff`, `content`, `created_at`) VALUES
(1, 1, 6, 0, 'Shop cho mình hỏi đơn hàng đã được xác nhận chưa?', '2026-10-03 04:00:00.000000'),
(2, 1, 2, 1, 'Shop đã tiếp nhận và đang chuẩn bị đơn hàng.', '2026-10-03 04:15:00.000000'),
(3, 7, 12, 0, 'Mình muốn kiểm tra tình trạng giao hàng.', '2026-11-02 07:00:00.000000'),
(4, 7, 3, 1, 'Đơn hàng đang được bàn giao cho đơn vị vận chuyển.', '2026-11-02 07:20:00.000000'),
(5, 13, 7, 0, 'Có thể đổi size nếu chưa giao không?', '2026-12-01 02:00:00.000000'),
(6, 13, 4, 1, 'Shop đã ghi nhận yêu cầu, vui lòng chờ xác nhận.', '2026-12-01 02:30:00.000000'),
(7, 12, 6, 0, 'lô', '2026-12-29 23:21:19.000000'),
(8, 12, 2, 1, 'what happend', '2026-12-29 23:21:50.000000'),
(9, 34, 19, 0, 'Zo', '2026-12-30 01:10:44.000000'),
(10, 35, 19, 0, 'zo', '2026-12-30 01:18:22.000000'),
(11, 35, 18, 1, 'alo', '2026-12-30 01:18:45.000000'),
(12, 35, 18, 1, 'xong r nhé cu', '2026-12-30 03:12:57.000000');

-- --------------------------------------------------------

--
-- Table structure for table `product`
--

CREATE TABLE `product` (
  `dtype` varchar(31) NOT NULL,
  `product_id` varchar(255) NOT NULL,
  `metric` tinyint(4) DEFAULT NULL,
  `name` varchar(255) DEFAULT NULL,
  `price` varchar(255) DEFAULT NULL,
  `brand` varchar(100) DEFAULT NULL,
  `product_type` varchar(100) DEFAULT NULL,
  `size_label` varchar(30) DEFAULT NULL,
  `sku` varchar(100) DEFAULT NULL,
  `sport` varchar(100) DEFAULT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Dumping data for table `product`
--

INSERT INTO `product` (`dtype`, `product_id`, `metric`, `name`, `price`, `brand`, `product_type`, `size_label`, `sku`, `sport`) VALUES
('SportCatalogItem', '1117c5a0-d22a-4da6-8de9-b8d3b30e5e44', 4, 'AÁo đấu', 'VND 229000', 'Không xxx', 'CLOTHING', 'M 42', 'SP018-M-42', 'Chạy bộ'),
('SportCatalogItem', '2e66c496-d2e3-4f7c-8943-c9e340503c05', 4, 'Ống tay', 'VND 2.04E+5', 'ccc', 'CLOTHING', 'L', 'SP021-L', 'Cầu lông'),
('SportCatalogItem', '2f3194de-8d81-43a9-9637-cf663640e8b8', 4, 'ABC', 'VND 3.774E+5', 'ADM', 'EQUIPMENT', 'M,40', 'SP013-M-40', 'Cầu lông'),
('SportCatalogItem', '31579ead-d197-4269-bf5c-e2190c67bf54', 4, 'Áo bóng đá số 12', 'VND 220000', 'Nike', 'CLOTHING', '40', 'SP014-40', 'Bóng đá'),
('SportCatalogItem', '71c13409-421a-46ba-8774-8b29a7d0eb01', 4, 'Cầu lông', 'VND 23000', 'Không', 'EQUIPMENT', 'M 42', 'SP015-M-42', 'Cầu lông'),
('SportCatalogItem', '94a5bc5d-f6ac-485f-a88b-7a67e032c19f', 4, 'gdgdjsjs', 'VND 545000', 'Nike', 'EQUIPMENT', 'L', 'SP022-L', 'Cầu lông'),
('SportCatalogItem', '987502ea-ce3d-4aa3-9561-625a20e97cdb', 4, 'XXX', 'VND 220000', 'Adidas', 'ACCESSORY', 'L', 'SP020-L', 'Cầu lông'),
('SportCatalogItem', 'd1d9af95-fb27-4025-ae6c-d1616b47f077', 4, 'Áo Man City', 'VND 229000', 'Không xxx', 'CLOTHING', 'M 42', 'SP019-M-42', 'Bóng đá'),
('SportCatalogItem', 'dfb644ae-8eef-4d60-9848-244fa2b4f464', 4, 'Áo Man City', 'VND 235000', 'Không xxx', 'CLOTHING', 'M 40', 'SP019-M-40', 'Bóng đá'),
('SportCatalogItem', 'e4021027-212e-493e-b46c-3a2d541a3597', 4, 'Cầu lông cao cấp', 'VND 79000', 'Không', 'EQUIPMENT', 'M 42', 'SP016-M-42', 'Cầu lông'),
('SportCatalogItem', 'f3cf6720-e807-4545-bc76-9355ec881323', 4, 'AÁo mưa', 'VND 79000', 'Không xxx', 'CLOTHING', 'M 42', 'SP017-M-42', 'Bóng đá'),
('SportCatalogItem', 'f643052d-a968-4d4d-9bf2-30059c82b50d', 4, 'Áo Man City', 'VND 259000', 'Không xxx', 'CLOTHING', 'M 45', 'SP019-M-45', 'Bóng đá'),
('SportCatalogItem', 'SP-PROD-001', 1, 'Áo đấu bóng đá Nike Dri-FIT', '650000', 'Nike', 'CLOTHING', 'M', 'SP01-M', 'Bóng đá'),
('SportCatalogItem', 'SP-PROD-002', 1, 'Áo đấu bóng đá Nike Dri-FIT', '650000', 'Nike', 'CLOTHING', 'L', 'SP01-L', 'Bóng đá'),
('SportCatalogItem', 'SP-PROD-003', 1, 'Giày đá bóng Adidas Predator', '1850000', 'Adidas', 'SHOES', '40', 'SP02-40', 'Bóng đá'),
('SportCatalogItem', 'SP-PROD-004', 1, 'Giày đá bóng Adidas Predator', '1850000', 'Adidas', 'SHOES', '42', 'SP02-42', 'Bóng đá'),
('SportCatalogItem', 'SP-PROD-005', 1, 'Bóng đá Puma Orbita', '520000', 'Puma', 'BALL', 'STD', 'SP03-STD', 'Bóng đá'),
('SportCatalogItem', 'SP-PROD-006', 1, 'Bóng đá Puma Orbita', '520000', 'Puma', 'BALL', 'PRO', 'SP03-PRO', 'Bóng đá'),
('SportCatalogItem', 'SP-PROD-007', 1, 'Quần short thể thao Nike', '390000', 'Nike', 'CLOTHING', 'M', 'SP04-M', 'Bóng đá'),
('SportCatalogItem', 'SP-PROD-008', 1, 'Quần short thể thao Nike', '390000', 'Nike', 'CLOTHING', 'L', 'SP04-L', 'Bóng đá'),
('SportCatalogItem', 'SP-PROD-009', 1, 'Vợt cầu lông Yonex Astrox', '2150000', 'Yonex', 'EQUIPMENT', 'STD', 'SP05-STD', 'Cầu lông'),
('SportCatalogItem', 'SP-PROD-010', 1, 'Vợt cầu lông Yonex Astrox', '2150000', 'Yonex', 'EQUIPMENT', 'PRO', 'SP05-PRO', 'Cầu lông'),
('SportCatalogItem', 'SP-PROD-011', 1, 'Ống cầu lông Yonex AS-30', '480000', 'Yonex', 'ACCESSORY', 'STD', 'SP06-STD', 'Cầu lông'),
('SportCatalogItem', 'SP-PROD-012', 1, 'Ống cầu lông Yonex AS-30', '480000', 'Yonex', 'ACCESSORY', 'PRO', 'SP06-PRO', 'Cầu lông'),
('SportCatalogItem', 'SP-PROD-013', 1, 'Giày chạy bộ Adidas Runfalcon', '1250000', 'Adidas', 'SHOES', '40', 'SP07-40', 'Chạy bộ'),
('SportCatalogItem', 'SP-PROD-014', 1, 'Giày chạy bộ Adidas Runfalcon', '1250000', 'Adidas', 'SHOES', '42', 'SP07-42', 'Chạy bộ'),
('SportCatalogItem', 'SP-PROD-015', 1, 'Áo chạy bộ Puma Active', '450000', 'Puma', 'CLOTHING', 'M', 'SP08-M', 'Chạy bộ'),
('SportCatalogItem', 'SP-PROD-016', 1, 'Áo chạy bộ Puma Active', '450000', 'Puma', 'CLOTHING', 'L', 'SP08-L', 'Chạy bộ'),
('SportCatalogItem', 'SP-PROD-017', 1, 'Bóng rổ Nike Elite', '720000', 'Nike', 'BALL', 'STD', 'SP09-STD', 'Bóng rổ'),
('SportCatalogItem', 'SP-PROD-018', 1, 'Bóng rổ Nike Elite', '720000', 'Nike', 'BALL', 'PRO', 'SP09-PRO', 'Bóng rổ'),
('SportCatalogItem', 'SP-PROD-019', 1, 'Giày bóng rổ Mizuno Wave', '2350000', 'Mizuno', 'SHOES', '40', 'SP10-40', 'Bóng rổ'),
('SportCatalogItem', 'SP-PROD-020', 1, 'Giày bóng rổ Mizuno Wave', '2350000', 'Mizuno', 'SHOES', '42', 'SP10-42', 'Bóng rổ'),
('SportCatalogItem', 'SP-PROD-021', 1, 'Tất thể thao Adidas', '120000', 'Adidas', 'ACCESSORY', 'STD', 'SP11-STD', 'Chạy bộ'),
('SportCatalogItem', 'SP-PROD-022', 1, 'Tất thể thao Adidas', '120000', 'Adidas', 'ACCESSORY', 'PRO', 'SP11-PRO', 'Chạy bộ'),
('SportCatalogItem', 'SP-PROD-023', 1, 'Balo thể thao Puma', '590000', 'Puma', 'ACCESSORY', 'STD', 'SP12-STD', 'Bóng đá'),
('SportCatalogItem', 'SP-PROD-024', 1, 'Balo thể thao Puma', '590000', 'Puma', 'ACCESSORY', 'PRO', 'SP12-PRO', 'Bóng đá');

-- --------------------------------------------------------

--
-- Table structure for table `products`
--

CREATE TABLE `products` (
  `id` bigint(20) NOT NULL,
  `name` varchar(200) NOT NULL,
  `brand` varchar(100) NOT NULL,
  `sport_id` bigint(20) NOT NULL,
  `category` enum('CLOTHING','BALL','EQUIPMENT','ACCESSORY','SHOES') NOT NULL,
  `base_price` decimal(15,2) NOT NULL,
  `description` text DEFAULT NULL,
  `image_url` varchar(500) DEFAULT NULL,
  `is_active` tinyint(1) NOT NULL DEFAULT 1,
  `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
  `updated_at` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
  `seller_id` bigint(20) DEFAULT NULL,
  `sales_channel` enum('ONLINE','POS','BOTH') NOT NULL DEFAULT 'BOTH'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Dumping data for table `products`
--

INSERT INTO `products` (`id`, `name`, `brand`, `sport_id`, `category`, `base_price`, `description`, `image_url`, `is_active`, `created_at`, `updated_at`, `seller_id`, `sales_channel`) VALUES
(1, 'Áo đấu bóng đá Nike Dri-FIT', 'Nike', 1, 'CLOTHING', 650000.00, 'Áo thể thao chính hãng', NULL, 1, '2026-12-29 07:47:31', '2026-12-29 07:47:31', NULL, 'BOTH'),
(2, 'Giày đá bóng Adidas Predator', 'Adidas', 1, 'SHOES', 1850000.00, 'Giày bóng đá', NULL, 1, '2026-12-29 07:47:31', '2026-12-29 07:47:31', NULL, 'BOTH'),
(3, 'Bóng đá Puma Orbita', 'Puma', 1, 'BALL', 520000.00, 'Bóng đá tiêu chuẩn', NULL, 1, '2026-12-29 07:47:31', '2026-12-29 07:47:31', NULL, 'BOTH'),
(4, 'Quần short thể thao Nike', 'Nike', 1, 'CLOTHING', 390000.00, 'Quần thể thao', NULL, 1, '2026-12-29 07:47:31', '2026-12-29 07:47:31', NULL, 'BOTH'),
(5, 'Vợt cầu lông Yonex Astrox', 'Yonex', 2, 'EQUIPMENT', 2150000.00, 'Vợt cầu lông', NULL, 1, '2026-12-29 07:47:31', '2026-12-29 07:47:31', NULL, 'BOTH'),
(6, 'Ống cầu lông Yonex AS-30', 'Yonex', 2, 'ACCESSORY', 480000.00, 'Ống cầu lông', NULL, 1, '2026-12-29 07:47:31', '2026-12-29 07:47:31', NULL, 'BOTH'),
(7, 'Giày chạy bộ Adidas Runfalcon', 'Adidas', 3, 'SHOES', 1250000.00, 'Giày chạy bộ', NULL, 1, '2026-12-29 07:47:31', '2026-12-29 07:47:31', NULL, 'BOTH'),
(8, 'Áo chạy bộ Puma Active', 'Puma', 3, 'CLOTHING', 450000.00, 'Áo chạy bộ', NULL, 1, '2026-12-29 07:47:31', '2026-12-29 07:47:31', NULL, 'BOTH'),
(9, 'Bóng rổ Nike Elite', 'Nike', 4, 'BALL', 720000.00, 'Bóng rổ', NULL, 1, '2026-12-29 07:47:31', '2026-12-29 07:47:31', NULL, 'BOTH'),
(10, 'Giày bóng rổ Mizuno Wave', 'Mizuno', 4, 'SHOES', 2350000.00, 'Giày bóng rổ', NULL, 1, '2026-12-29 07:47:31', '2026-12-29 07:47:31', NULL, 'BOTH'),
(11, 'Tất thể thao Adidas', 'Adidas', 3, 'ACCESSORY', 120000.00, 'Tất thể thao', NULL, 1, '2026-12-29 07:47:31', '2026-12-29 07:47:31', NULL, 'BOTH'),
(12, 'Balo thể thao Puma', 'Puma', 1, 'ACCESSORY', 590000.00, 'Balo thể thao', NULL, 1, '2026-12-29 07:47:31', '2026-12-29 07:47:31', NULL, 'BOTH'),
(13, 'ABC', 'ADM', 2, 'EQUIPMENT', 370000.00, '', 'http://localhost:8080/images/a4731439-8434-45e4-ad6e-cc69f677d8ac.jpg', 1, '2026-12-29 07:51:43', '2026-12-30 11:29:55', NULL, 'BOTH'),
(14, 'Áo bóng đá số 12', 'Nike', 1, 'CLOTHING', 200000.00, 'áo thoáng mát cho người chơi bóng đá', 'http://localhost:8080/images/7cd05706-94a8-4487-b840-f58804af9d81.jpg', 1, '2026-12-30 07:15:39', '2026-12-30 07:15:39', 2, 'BOTH'),
(15, 'Cầu lông', 'Không', 2, 'EQUIPMENT', 20000.00, 'Cầu lông bình thường', 'http://localhost:8080/images/955b3e1e-4562-42a9-8190-669b5813da33.jpg', 1, '2026-12-30 07:17:43', '2026-12-30 07:17:43', 2, 'BOTH'),
(16, 'Cầu lông cao cấp', 'Không', 2, 'EQUIPMENT', 0.00, 'cầu lông cao cấp sản xuất tại đức', 'http://localhost:8080/images/676e8b37-7b97-42d8-b29d-7b944188297a.jpg', 1, '2026-12-30 07:37:40', '2026-12-30 07:37:40', 18, 'BOTH'),
(17, 'AÁo mưa', 'Không xxx', 1, 'CLOTHING', 0.00, '', 'http://localhost:8080/images/676e8b37-7b97-42d8-b29d-7b944188297a.jpg', 1, '2026-12-30 07:53:04', '2026-12-30 07:53:04', 18, 'BOTH'),
(18, 'AÁo đấu', 'Không xxx', 3, 'CLOTHING', 200000.00, 'Áo', 'http://localhost:8080/images/4aff11c9-5064-4bb7-8604-46462d046166.jpg', 1, '2026-12-30 08:17:13', '2026-12-30 08:17:13', 18, 'BOTH'),
(19, 'Áo Man City', 'Không xxx', 1, 'CLOTHING', 200000.00, '', 'http://localhost:8080/images/4aff11c9-5064-4bb7-8604-46462d046166.jpg', 1, '2026-12-30 08:53:17', '2026-12-30 08:53:17', 18, 'BOTH'),
(20, 'XXX', 'Adidas', 2, 'ACCESSORY', 200000.00, '', 'http://localhost:8080/images/1c42caf3-430f-4e10-9304-3f81f1e6297e.jpg', 1, '2026-12-30 09:55:33', '2026-12-30 11:09:38', 18, 'BOTH'),
(21, 'Ống tay', 'ccc', 2, 'CLOTHING', 200000.00, '', 'http://localhost:8080/images/8db9a6dd-cedd-44a0-977c-701e77dff360.jpg', 1, '2026-12-30 10:40:22', '2026-12-30 11:32:24', NULL, 'BOTH'),
(22, 'gdgdjsjs', 'Nike', 2, 'EQUIPMENT', 545000.00, '', 'http://localhost:8080/images/1b317e51-de6c-435a-be6a-d6d661d97a6b.jpg', 1, '2027-01-01 04:39:16', '2027-01-01 04:39:16', 18, 'BOTH');

-- --------------------------------------------------------

--
-- Table structure for table `product_categories`
--

CREATE TABLE `product_categories` (
  `product_product_id` varchar(255) NOT NULL,
  `categories` varchar(255) DEFAULT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Dumping data for table `product_categories`
--

INSERT INTO `product_categories` (`product_product_id`, `categories`) VALUES
('SP-PROD-001', 'CLOTHING'),
('SP-PROD-002', 'CLOTHING'),
('SP-PROD-003', 'SHOES'),
('SP-PROD-004', 'SHOES'),
('SP-PROD-005', 'BALL'),
('SP-PROD-006', 'BALL'),
('SP-PROD-007', 'CLOTHING'),
('SP-PROD-008', 'CLOTHING'),
('SP-PROD-009', 'EQUIPMENT'),
('SP-PROD-010', 'EQUIPMENT'),
('SP-PROD-011', 'ACCESSORY'),
('SP-PROD-012', 'ACCESSORY'),
('SP-PROD-013', 'SHOES'),
('SP-PROD-014', 'SHOES'),
('SP-PROD-015', 'CLOTHING'),
('SP-PROD-016', 'CLOTHING'),
('SP-PROD-017', 'BALL'),
('SP-PROD-018', 'BALL'),
('SP-PROD-019', 'SHOES'),
('SP-PROD-020', 'SHOES'),
('SP-PROD-021', 'ACCESSORY'),
('SP-PROD-022', 'ACCESSORY'),
('SP-PROD-023', 'ACCESSORY'),
('SP-PROD-024', 'ACCESSORY'),
('2f3194de-8d81-43a9-9637-cf663640e8b8', 'EQUIPMENT'),
('2f3194de-8d81-43a9-9637-cf663640e8b8', 'ADM'),
('2f3194de-8d81-43a9-9637-cf663640e8b8', 'Cầu lông'),
('31579ead-d197-4269-bf5c-e2190c67bf54', 'CLOTHING'),
('31579ead-d197-4269-bf5c-e2190c67bf54', 'Nike'),
('31579ead-d197-4269-bf5c-e2190c67bf54', 'Bóng đá'),
('71c13409-421a-46ba-8774-8b29a7d0eb01', 'EQUIPMENT'),
('71c13409-421a-46ba-8774-8b29a7d0eb01', 'Không'),
('71c13409-421a-46ba-8774-8b29a7d0eb01', 'Cầu lông'),
('e4021027-212e-493e-b46c-3a2d541a3597', 'EQUIPMENT'),
('e4021027-212e-493e-b46c-3a2d541a3597', 'Không'),
('e4021027-212e-493e-b46c-3a2d541a3597', 'Cầu lông'),
('f3cf6720-e807-4545-bc76-9355ec881323', 'CLOTHING'),
('f3cf6720-e807-4545-bc76-9355ec881323', 'Không xxx'),
('f3cf6720-e807-4545-bc76-9355ec881323', 'Bóng đá'),
('1117c5a0-d22a-4da6-8de9-b8d3b30e5e44', 'CLOTHING'),
('1117c5a0-d22a-4da6-8de9-b8d3b30e5e44', 'Không xxx'),
('1117c5a0-d22a-4da6-8de9-b8d3b30e5e44', 'Chạy bộ'),
('d1d9af95-fb27-4025-ae6c-d1616b47f077', 'CLOTHING'),
('d1d9af95-fb27-4025-ae6c-d1616b47f077', 'Không xxx'),
('d1d9af95-fb27-4025-ae6c-d1616b47f077', 'Bóng đá'),
('dfb644ae-8eef-4d60-9848-244fa2b4f464', 'CLOTHING'),
('dfb644ae-8eef-4d60-9848-244fa2b4f464', 'Không xxx'),
('dfb644ae-8eef-4d60-9848-244fa2b4f464', 'Bóng đá'),
('f643052d-a968-4d4d-9bf2-30059c82b50d', 'CLOTHING'),
('f643052d-a968-4d4d-9bf2-30059c82b50d', 'Không xxx'),
('f643052d-a968-4d4d-9bf2-30059c82b50d', 'Bóng đá'),
('987502ea-ce3d-4aa3-9561-625a20e97cdb', 'ACCESSORY'),
('987502ea-ce3d-4aa3-9561-625a20e97cdb', 'Adidas'),
('987502ea-ce3d-4aa3-9561-625a20e97cdb', 'Cầu lông'),
('2e66c496-d2e3-4f7c-8943-c9e340503c05', 'CLOTHING'),
('2e66c496-d2e3-4f7c-8943-c9e340503c05', 'ccc'),
('2e66c496-d2e3-4f7c-8943-c9e340503c05', 'Cầu lông'),
('94a5bc5d-f6ac-485f-a88b-7a67e032c19f', 'Nike'),
('94a5bc5d-f6ac-485f-a88b-7a67e032c19f', 'EQUIPMENT'),
('94a5bc5d-f6ac-485f-a88b-7a67e032c19f', 'Cầu lông');

-- --------------------------------------------------------

--
-- Table structure for table `product_reviews`
--

CREATE TABLE `product_reviews` (
  `id` bigint(20) NOT NULL,
  `order_id` bigint(20) NOT NULL,
  `product_id` bigint(20) NOT NULL,
  `user_id` bigint(20) NOT NULL,
  `rating` tinyint(4) NOT NULL CHECK (`rating` between 1 and 5),
  `comment` varchar(1000) DEFAULT NULL,
  `created_at` timestamp NOT NULL DEFAULT current_timestamp()
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Dumping data for table `product_reviews`
--

INSERT INTO `product_reviews` (`id`, `order_id`, `product_id`, `user_id`, `rating`, `comment`, `created_at`) VALUES
(1, 1, 1, 6, 5, 'Sản phẩm tốt, đóng gói cẩn thận.', '2026-10-03 11:00:00'),
(2, 1, 4, 6, 4, 'Chất lượng tốt, đúng mô tả.', '2026-10-03 11:00:00'),
(3, 2, 2, 7, 5, 'Giày đẹp, đi rất thoải mái.', '2026-10-08 11:00:00'),
(4, 2, 5, 7, 4, 'Vợt chắc chắn, giao hàng nhanh.', '2026-10-08 11:00:00'),
(5, 3, 3, 8, 5, 'Bóng tốt, chất lượng ổn.', '2026-10-14 11:00:00'),
(6, 3, 6, 8, 4, 'Sản phẩm đúng mô tả.', '2026-10-14 11:00:00'),
(7, 4, 4, 9, 5, 'Quần mặc thoải mái.', '2026-10-19 11:00:00'),
(8, 4, 7, 9, 4, 'Giày nhẹ, phù hợp chạy bộ.', '2026-10-19 11:00:00'),
(9, 6, 6, 11, 5, 'Cầu lông chất lượng tốt.', '2026-10-29 11:00:00'),
(10, 6, 9, 11, 4, 'Bóng rổ cầm chắc tay.', '2026-10-29 11:00:00'),
(11, 7, 7, 12, 5, 'Giày đẹp và êm.', '2026-11-02 11:00:00'),
(12, 7, 10, 12, 4, 'Sản phẩm tốt.', '2026-11-02 11:00:00'),
(13, 8, 8, 13, 5, 'Áo đẹp, thoáng mát.', '2026-11-06 11:00:00'),
(14, 8, 11, 13, 4, 'Tất thể thao sử dụng tốt.', '2026-11-06 11:00:00'),
(15, 35, 18, 19, 5, '', '2026-12-30 04:13:06');

-- --------------------------------------------------------

--
-- Table structure for table `product_variants`
--

CREATE TABLE `product_variants` (
  `id` bigint(20) NOT NULL,
  `product_id` bigint(20) NOT NULL,
  `sku` varchar(50) NOT NULL,
  `size_label` varchar(30) NOT NULL,
  `price_override` decimal(15,2) DEFAULT NULL,
  `salespoint_product_id` varchar(64) DEFAULT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Dumping data for table `product_variants`
--

INSERT INTO `product_variants` (`id`, `product_id`, `sku`, `size_label`, `price_override`, `salespoint_product_id`) VALUES
(1, 1, 'SP01-M', 'M', NULL, 'SP-PROD-001'),
(2, 1, 'SP01-L', 'L', NULL, 'SP-PROD-002'),
(3, 2, 'SP02-40', '40', NULL, 'SP-PROD-003'),
(4, 2, 'SP02-42', '42', NULL, 'SP-PROD-004'),
(5, 3, 'SP03-STD', 'STD', NULL, 'SP-PROD-005'),
(6, 3, 'SP03-PRO', 'PRO', NULL, 'SP-PROD-006'),
(7, 4, 'SP04-M', 'M', NULL, 'SP-PROD-007'),
(8, 4, 'SP04-L', 'L', NULL, 'SP-PROD-008'),
(9, 5, 'SP05-STD', 'STD', NULL, 'SP-PROD-009'),
(10, 5, 'SP05-PRO', 'PRO', NULL, 'SP-PROD-010'),
(11, 6, 'SP06-STD', 'STD', NULL, 'SP-PROD-011'),
(12, 6, 'SP06-PRO', 'PRO', NULL, 'SP-PROD-012'),
(13, 7, 'SP07-40', '40', NULL, 'SP-PROD-013'),
(14, 7, 'SP07-42', '42', NULL, 'SP-PROD-014'),
(15, 8, 'SP08-M', 'M', NULL, 'SP-PROD-015'),
(16, 8, 'SP08-L', 'L', NULL, 'SP-PROD-016'),
(17, 9, 'SP09-STD', 'STD', NULL, 'SP-PROD-017'),
(18, 9, 'SP09-PRO', 'PRO', NULL, 'SP-PROD-018'),
(19, 10, 'SP10-40', '40', NULL, 'SP-PROD-019'),
(20, 10, 'SP10-42', '42', NULL, 'SP-PROD-020'),
(21, 11, 'SP11-STD', 'STD', NULL, 'SP-PROD-021'),
(22, 11, 'SP11-PRO', 'PRO', NULL, 'SP-PROD-022'),
(23, 12, 'SP12-STD', 'STD', NULL, 'SP-PROD-023'),
(24, 12, 'SP12-PRO', 'PRO', NULL, 'SP-PROD-024'),
(25, 13, 'SP013-M-40', 'M,40', NULL, '2f3194de-8d81-43a9-9637-cf663640e8b8'),
(26, 14, 'SP014-40', '40', 220000.00, '31579ead-d197-4269-bf5c-e2190c67bf54'),
(27, 15, 'SP015-M-42', 'M 42', 23000.00, '71c13409-421a-46ba-8774-8b29a7d0eb01'),
(28, 16, 'SP016-M-42', 'M 42', 79000.00, 'e4021027-212e-493e-b46c-3a2d541a3597'),
(29, 17, 'SP017-M-42', 'M 42', 79000.00, 'f3cf6720-e807-4545-bc76-9355ec881323'),
(30, 18, 'SP018-M-42', 'M 42', 229000.00, '1117c5a0-d22a-4da6-8de9-b8d3b30e5e44'),
(31, 19, 'SP019-M-42', 'M 42', 229000.00, 'd1d9af95-fb27-4025-ae6c-d1616b47f077'),
(32, 19, 'SP019-M-40', 'M 40', 235000.00, 'dfb644ae-8eef-4d60-9848-244fa2b4f464'),
(33, 19, 'SP019-M-45', 'M 45', 259000.00, 'f643052d-a968-4d4d-9bf2-30059c82b50d'),
(34, 20, 'SP020-L', 'L', 220000.00, '987502ea-ce3d-4aa3-9561-625a20e97cdb'),
(35, 21, 'SP021-L', 'L', NULL, '2e66c496-d2e3-4f7c-8943-c9e340503c05'),
(36, 22, 'SP022-L', 'L', NULL, '94a5bc5d-f6ac-485f-a88b-7a67e032c19f');

-- --------------------------------------------------------

--
-- Table structure for table `sepay_checkout_sessions`
--

CREATE TABLE `sepay_checkout_sessions` (
  `invoice` varchar(32) NOT NULL,
  `buyer_id` bigint(20) NOT NULL,
  `total_amount` decimal(15,2) NOT NULL,
  `snapshot` mediumtext NOT NULL,
  `created_at` timestamp NOT NULL DEFAULT current_timestamp()
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Dumping data for table `sepay_checkout_sessions`
--

INSERT INTO `sepay_checkout_sessions` (`invoice`, `buyer_id`, `total_amount`, `snapshot`, `created_at`) VALUES
('INV000003', 3, 1000000.00, '{\"orderCode\":\"SP-1014-0003\",\"customerId\":3,\"amount\":1000000}', '2026-10-14 03:30:00'),
('INV000005', 5, 2600000.00, '{\"orderCode\":\"SP-1025-0005\",\"customerId\":5,\"amount\":2600000}', '2026-10-25 03:30:00'),
('INV000009', 9, 1310000.00, '{\"orderCode\":\"SP-1111-0009\",\"customerId\":9,\"amount\":1310000}', '2026-11-11 03:30:00'),
('INV000011', 11, 1920000.00, '{\"orderCode\":\"SP-1120-0011\",\"customerId\":11,\"amount\":1920000}', '2026-11-20 03:30:00'),
('INV000015', 4, 1000000.00, '{\"orderCode\":\"SP-1208-0015\",\"customerId\":4,\"amount\":1000000}', '2026-12-08 03:30:00'),
('INV000017', 6, 2600000.00, '{\"orderCode\":\"SP-1214-0017\",\"customerId\":6,\"amount\":2600000}', '2026-12-14 03:30:00'),
('INV000021', 10, 1260000.00, '{\"orderCode\":\"SP-1224-0021\",\"customerId\":10,\"amount\":1260000}', '2026-12-24 03:30:00'),
('INV000023', 1, 1970000.00, '{\"orderCode\":\"SP-1227-0023\",\"customerId\":1,\"amount\":1970000}', '2026-12-27 03:30:00');

-- --------------------------------------------------------

--
-- Table structure for table `sports`
--

CREATE TABLE `sports` (
  `id` bigint(20) NOT NULL,
  `name` varchar(100) NOT NULL,
  `description` text DEFAULT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Dumping data for table `sports`
--

INSERT INTO `sports` (`id`, `name`, `description`) VALUES
(1, 'Bóng đá', 'Dụng cụ và trang phục bóng đá'),
(2, 'Cầu lông', 'Vợt, cầu và phụ kiện cầu lông'),
(3, 'Chạy bộ', 'Giày và phụ kiện chạy bộ'),
(4, 'Bóng rổ', 'Dụng cụ bóng rổ'),
(5, 'Bóng chuyền', 'Dụng cụ và trang phục bóng chuyền'),
(6, 'Tennis', 'Vợt và phụ kiện tennis'),
(7, 'Pickleball', 'Vợt và phụ kiện pickleball');

-- --------------------------------------------------------

--
-- Table structure for table `sport_products`
--

CREATE TABLE `sport_products` (
  `id` bigint(20) NOT NULL,
  `name` varchar(150) NOT NULL,
  `type` varchar(100) DEFAULT NULL,
  `sport` varchar(100) DEFAULT NULL,
  `brand` varchar(100) DEFAULT NULL,
  `image_url` varchar(500) DEFAULT NULL,
  `description` text DEFAULT NULL,
  `base_price` decimal(12,2) NOT NULL,
  `active` tinyint(1) DEFAULT 1
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Dumping data for table `sport_products`
--

INSERT INTO `sport_products` (`id`, `name`, `type`, `sport`, `brand`, `image_url`, `description`, `base_price`, `active`) VALUES
(1, 'Áo đấu bóng đá Nike Dri-FIT', 'CLOTHING', 'Bóng đá', 'Nike', NULL, 'Sản phẩm tương thích module cũ', 650000.00, 1),
(2, 'Vợt cầu lông Yonex Astrox', 'EQUIPMENT', 'Cầu lông', 'Yonex', NULL, 'Sản phẩm tương thích module cũ', 2150000.00, 1),
(3, 'Giày chạy bộ Adidas Runfalcon', 'SHOES', 'Chạy bộ', 'Adidas', NULL, 'Sản phẩm tương thích module cũ', 1250000.00, 1),
(4, 'Bóng rổ Nike Elite', 'BALL', 'Bóng rổ', 'Nike', NULL, 'Sản phẩm tương thích module cũ', 720000.00, 1);

-- --------------------------------------------------------

--
-- Table structure for table `suppliers`
--

CREATE TABLE `suppliers` (
  `id` bigint(20) NOT NULL,
  `name` varchar(200) NOT NULL,
  `phone` varchar(30) DEFAULT NULL,
  `email` varchar(150) DEFAULT NULL,
  `address` varchar(500) DEFAULT NULL,
  `created_at` timestamp NOT NULL DEFAULT current_timestamp()
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Dumping data for table `suppliers`
--

INSERT INTO `suppliers` (`id`, `name`, `phone`, `email`, `address`, `created_at`) VALUES
(1, 'Công ty Thể thao Việt', NULL, NULL, NULL, '2026-12-30 09:57:19'),
(2, 'Nhà phân phối SportHub', NULL, NULL, NULL, '2026-12-30 09:57:19'),
(3, 'Công ty Thiết bị Minh Phát', NULL, NULL, NULL, '2026-12-30 09:57:19'),
(4, 'Nguyễn Ly', '0987655555', 'lynguyen@gmail.com', 'Số 12 Quận HCM', '2026-12-30 03:02:08');

-- --------------------------------------------------------

--
-- Table structure for table `supplier_products`
--

CREATE TABLE `supplier_products` (
  `id` bigint(20) NOT NULL,
  `supplier_id` bigint(20) NOT NULL,
  `product_id` bigint(20) NOT NULL,
  `created_at` timestamp NOT NULL DEFAULT current_timestamp()
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Dumping data for table `supplier_products`
--

INSERT INTO `supplier_products` (`id`, `supplier_id`, `product_id`, `created_at`) VALUES
(1, 1, 1, '2026-12-30 09:57:19'),
(2, 1, 2, '2026-12-30 09:57:19'),
(3, 1, 3, '2026-12-30 09:57:19'),
(4, 2, 4, '2026-12-30 09:57:19'),
(5, 2, 5, '2026-12-30 09:57:19'),
(6, 2, 6, '2026-12-30 09:57:19'),
(7, 3, 7, '2026-12-30 09:57:19'),
(8, 3, 8, '2026-12-30 09:57:19'),
(9, 3, 9, '2026-12-30 09:57:19'),
(10, 1, 13, '2026-12-30 09:57:19'),
(16, 4, 21, '2026-12-30 03:40:22'),
(17, 4, 3, '2026-12-30 03:52:08'),
(18, 3, 13, '2026-12-30 04:10:25'),
(19, 2, 20, '2026-12-30 04:15:10');

-- --------------------------------------------------------

--
-- Table structure for table `unique_inventory_item`
--

CREATE TABLE `unique_inventory_item` (
  `inventory_item_id` varchar(255) NOT NULL,
  `quantity_amount` decimal(38,2) DEFAULT NULL,
  `quantity_metric` tinyint(4) DEFAULT NULL,
  `product_product_id` varchar(255) DEFAULT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Dumping data for table `unique_inventory_item`
--

INSERT INTO `unique_inventory_item` (`inventory_item_id`, `quantity_amount`, `quantity_metric`, `product_product_id`) VALUES
('1bbbad6a-b7ad-4628-acb0-0163625e031f', 8.00, 4, '94a5bc5d-f6ac-485f-a88b-7a67e032c19f'),
('3f0a4869-1a82-4f16-9c39-85039ffddcf0', 22.00, 4, 'f643052d-a968-4d4d-9bf2-30059c82b50d'),
('4f5ab5c7-e87c-4406-8e44-9abb78a073cf', 991.00, 4, '987502ea-ce3d-4aa3-9561-625a20e97cdb'),
('4ff57be4-4b6e-431b-8aba-fed0e86273f6', 13.00, 4, 'dfb644ae-8eef-4d60-9848-244fa2b4f464'),
('5d4b7668-15d7-4522-af77-4358c051fddb', 332.00, 4, 'f3cf6720-e807-4545-bc76-9355ec881323'),
('6775c79e-059e-11f2-b05b-b4a9fc102f7a', 52.00, 4, 'SP-PROD-001'),
('6775c844-059e-11f2-b05b-b4a9fc102f7a', 13.00, 4, 'SP-PROD-003'),
('6775c8c4-059e-11f2-b05b-b4a9fc102f7a', 29.00, 4, 'SP-PROD-005'),
('6775c967-059e-11f2-b05b-b4a9fc102f7a', 26.00, 4, 'SP-PROD-007'),
('6775c9d3-059e-11f2-b05b-b4a9fc102f7a', 59.00, 4, 'SP-PROD-009'),
('6775ca3b-059e-11f2-b05b-b4a9fc102f7a', 55.00, 4, 'SP-PROD-011'),
('6775cab7-059e-11f2-b05b-b4a9fc102f7a', 46.00, 4, 'SP-PROD-013'),
('6775cb24-059e-11f2-b05b-b4a9fc102f7a', 49.00, 4, 'SP-PROD-015'),
('6775cb8d-059e-11f2-b05b-b4a9fc102f7a', 14.00, 4, 'SP-PROD-017'),
('6775cbf8-059e-11f2-b05b-b4a9fc102f7a', 17.00, 4, 'SP-PROD-019'),
('6775cc72-059e-11f2-b05b-b4a9fc102f7a', 26.00, 4, 'SP-PROD-021'),
('6775cce0-059e-11f2-b05b-b4a9fc102f7a', 50.00, 4, 'SP-PROD-023'),
('6c6115d6-f9e5-4bea-a0f7-fe6f7d263d88', 1.00, 4, '1117c5a0-d22a-4da6-8de9-b8d3b30e5e44'),
('6f05b517-ff2b-4dd9-af12-63a775928706', 117.00, 4, '2f3194de-8d81-43a9-9637-cf663640e8b8'),
('98ef14ef-92b2-42cf-bd48-6654a3634802', 40.00, 4, '2e66c496-d2e3-4f7c-8943-c9e340503c05'),
('ac52290f-3c43-4f53-91e8-8c9a64f4a0f6', 12.00, 4, 'd1d9af95-fb27-4025-ae6c-d1616b47f077'),
('c5394453-731e-446b-b627-a95e08615f06', 5.00, 4, 'e4021027-212e-493e-b46c-3a2d541a3597'),
('cafedcce-10ce-4c4a-9a4e-44f0790b5a36', 94.00, 4, '31579ead-d197-4269-bf5c-e2190c67bf54'),
('fc59746c-8ab0-4065-8b56-743a07b63f54', 32.00, 4, '71c13409-421a-46ba-8774-8b29a7d0eb01'),
('UI-002', 19.00, 4, 'SP-PROD-002'),
('UI-004', 59.00, 4, 'SP-PROD-004'),
('UI-006', 27.00, 4, 'SP-PROD-006'),
('UI-008', 20.00, 4, 'SP-PROD-008'),
('UI-010', 18.00, 4, 'SP-PROD-010'),
('UI-012', 59.00, 4, 'SP-PROD-012'),
('UI-014', 17.00, 4, 'SP-PROD-014'),
('UI-016', 39.00, 4, 'SP-PROD-016'),
('UI-018', 13.00, 4, 'SP-PROD-018'),
('UI-020', 25.00, 4, 'SP-PROD-020'),
('UI-022', 44.00, 4, 'SP-PROD-022'),
('UI-024', 13.00, 4, 'SP-PROD-024');

-- --------------------------------------------------------

--
-- Table structure for table `users`
--

CREATE TABLE `users` (
  `id` bigint(20) NOT NULL,
  `username` varchar(100) NOT NULL,
  `email` varchar(150) NOT NULL,
  `password_hash` varchar(255) NOT NULL,
  `full_name` varchar(150) NOT NULL,
  `phone` varchar(20) DEFAULT NULL,
  `role` enum('ROLE_CUSTOMER','ROLE_SELLER','ROLE_ADMIN') NOT NULL DEFAULT 'ROLE_CUSTOMER',
  `is_active` tinyint(1) NOT NULL DEFAULT 1,
  `enabled` tinyint(1) NOT NULL DEFAULT 1,
  `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
  `updated_at` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp()
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

--
-- Dumping data for table `users`
--

INSERT INTO `users` (`id`, `username`, `email`, `password_hash`, `full_name`, `phone`, `role`, `is_active`, `enabled`, `created_at`, `updated_at`) VALUES
(1, 'admin', 'admin@sportstore.local', '$2y$10$aYQT54in9ZXlJqZNt9JdxeRAtjliWbsNMYsqXRlk7jqtMOUYXmj1W', 'Quản trị viên hệ thống', '0905000001', 'ROLE_ADMIN', 1, 1, '2026-12-29 07:47:30', '2026-12-29 07:56:36'),
(2, 'seller', 'seller@sportstore.local', '$2y$10$aYQT54in9ZXlJqZNt9JdxeRAtjliWbsNMYsqXRlk7jqtMOUYXmj1W', 'Nguyễn Minh Khang', '0905000002', 'ROLE_SELLER', 1, 1, '2026-12-29 07:47:30', '2026-12-29 07:47:30'),
(3, 'seller01', 'seller01@sportstore.local', '$2y$10$aYQT54in9ZXlJqZNt9JdxeRAtjliWbsNMYsqXRlk7jqtMOUYXmj1W', 'Trần Quốc Bảo', '0905000003', 'ROLE_SELLER', 1, 1, '2026-12-29 07:47:30', '2026-12-29 07:47:30'),
(4, 'seller02', 'seller02@sportstore.local', '$2y$10$aYQT54in9ZXlJqZNt9JdxeRAtjliWbsNMYsqXRlk7jqtMOUYXmj1W', 'Lê Hoàng Nam', '0905000004', 'ROLE_SELLER', 1, 1, '2026-12-29 07:47:30', '2026-12-29 07:47:30'),
(5, 'seller03', 'seller03@sportstore.local', '$2y$10$aYQT54in9ZXlJqZNt9JdxeRAtjliWbsNMYsqXRlk7jqtMOUYXmj1W', 'Phạm Đức Huy', '0905000005', 'ROLE_SELLER', 1, 1, '2026-12-29 07:47:30', '2026-12-29 07:47:30'),
(6, 'buyer', 'buyer@example.com', '$2y$10$aYQT54in9ZXlJqZNt9JdxeRAtjliWbsNMYsqXRlk7jqtMOUYXmj1W', 'Buyer01', '0912000006', 'ROLE_CUSTOMER', 1, 1, '2026-12-29 07:47:30', '2026-12-30 07:23:20'),
(7, 'customer01', 'customer01@example.com', '$2y$10$aYQT54in9ZXlJqZNt9JdxeRAtjliWbsNMYsqXRlk7jqtMOUYXmj1W', 'Nguyễn Thị Lan', '0912000007', 'ROLE_CUSTOMER', 1, 1, '2026-12-29 07:47:30', '2026-12-29 07:47:30'),
(8, 'customer02', 'customer02@example.com', '$2y$10$aYQT54in9ZXlJqZNt9JdxeRAtjliWbsNMYsqXRlk7jqtMOUYXmj1W', 'Trần Văn Minh', '0912000008', 'ROLE_CUSTOMER', 1, 1, '2026-12-29 07:47:30', '2026-12-29 07:47:30'),
(9, 'customer03', 'customer03@example.com', '$2y$10$aYQT54in9ZXlJqZNt9JdxeRAtjliWbsNMYsqXRlk7jqtMOUYXmj1W', 'Lê Thị Ngọc', '0912000009', 'ROLE_CUSTOMER', 1, 1, '2026-12-29 07:47:30', '2026-12-29 07:47:30'),
(10, 'customer04', 'customer04@example.com', '$2y$10$aYQT54in9ZXlJqZNt9JdxeRAtjliWbsNMYsqXRlk7jqtMOUYXmj1W', 'Phạm Hoàng Long', '0912000010', 'ROLE_CUSTOMER', 1, 1, '2026-12-29 07:47:30', '2026-12-29 07:47:30'),
(11, 'customer05', 'customer05@example.com', '$2y$10$aYQT54in9ZXlJqZNt9JdxeRAtjliWbsNMYsqXRlk7jqtMOUYXmj1W', 'Võ Thị Mai', '0912000011', 'ROLE_CUSTOMER', 1, 1, '2026-12-29 07:47:30', '2026-12-29 07:47:30'),
(12, 'customer06', 'customer06@example.com', '$2y$10$aYQT54in9ZXlJqZNt9JdxeRAtjliWbsNMYsqXRlk7jqtMOUYXmj1W', 'Đặng Quốc Anh', '0912000012', 'ROLE_CUSTOMER', 1, 1, '2026-12-29 07:47:30', '2026-12-29 07:47:30'),
(13, 'customer07', 'customer07@example.com', '$2y$10$aYQT54in9ZXlJqZNt9JdxeRAtjliWbsNMYsqXRlk7jqtMOUYXmj1W', 'Bùi Thanh Hà', '0912000013', 'ROLE_CUSTOMER', 1, 1, '2026-12-29 07:47:30', '2026-12-29 07:47:30'),
(14, 'customer08', 'customer08@example.com', '$2y$10$aYQT54in9ZXlJqZNt9JdxeRAtjliWbsNMYsqXRlk7jqtMOUYXmj1W', 'Đỗ Minh Tâm', '0912000014', 'ROLE_CUSTOMER', 1, 1, '2026-12-29 07:47:30', '2026-12-29 07:47:30'),
(15, 'customer09', 'customer09@example.com', '$2y$10$aYQT54in9ZXlJqZNt9JdxeRAtjliWbsNMYsqXRlk7jqtMOUYXmj1W', 'Huỳnh Gia Bảo', '0912000015', 'ROLE_CUSTOMER', 1, 1, '2026-12-29 07:47:30', '2026-12-29 07:47:30'),
(16, 'customer10', 'customer10@example.com', '$2y$10$aYQT54in9ZXlJqZNt9JdxeRAtjliWbsNMYsqXRlk7jqtMOUYXmj1W', 'Phan Thuỳ Dương', '0912000016', 'ROLE_CUSTOMER', 1, 1, '2026-12-29 07:47:30', '2026-12-29 07:47:30'),
(17, 'admin1', 'admin@gmai.com', '$2a$10$B8mbhBvJ8WdClNYL1Sp0jOec9Y7lt.OWpPvF2h97pTcN69pqNr85u', 'AAA', '33333333', 'ROLE_ADMIN', 1, 1, '2026-12-30 05:43:13', '2026-12-30 05:43:13'),
(18, 'testseller', 'seller00@gmai.com', '$2a$10$jlVlDvchT.3PYvVn/0Tlp.XnRE623M4tW/Pwy4PV03ej9kEZMON36', '44444', '44444', 'ROLE_SELLER', 1, 1, '2026-12-30 05:47:04', '2026-12-30 05:47:04'),
(19, 'buyer02', 'buyer02@example.com', '$2a$10$p7u3qXXZjEy/8bKNwBmA9u61Cp98kNLAvuN6LEPpvpAPbJpR4st4q', 'Buyer02', '0912000026', 'ROLE_CUSTOMER', 1, 1, '2026-12-30 08:07:27', '2026-12-30 08:07:27');

--
-- Indexes for dumped tables
--

--
-- Indexes for table `brands`
--
ALTER TABLE `brands`
  ADD PRIMARY KEY (`id`),
  ADD UNIQUE KEY `name` (`name`);

--
-- Indexes for table `carts`
--
ALTER TABLE `carts`
  ADD PRIMARY KEY (`id`),
  ADD UNIQUE KEY `user_id` (`user_id`);

--
-- Indexes for table `cart_items`
--
ALTER TABLE `cart_items`
  ADD PRIMARY KEY (`id`),
  ADD UNIQUE KEY `uk_cart_variant` (`cart_id`,`variant_id`),
  ADD KEY `fk_cart_item_variant` (`variant_id`);

--
-- Indexes for table `categories`
--
ALTER TABLE `categories`
  ADD PRIMARY KEY (`id`);

--
-- Indexes for table `customers`
--
ALTER TABLE `customers`
  ADD PRIMARY KEY (`id`),
  ADD UNIQUE KEY `phone` (`phone`),
  ADD UNIQUE KEY `user_id` (`user_id`);

--
-- Indexes for table `favorite_products`
--
ALTER TABLE `favorite_products`
  ADD PRIMARY KEY (`user_id`,`product_id`),
  ADD KEY `fk_favorite_product` (`product_id`);

--
-- Indexes for table `inventory`
--
ALTER TABLE `inventory`
  ADD PRIMARY KEY (`id`),
  ADD UNIQUE KEY `variant_id` (`variant_id`),
  ADD KEY `idx_inventory_low_stock` (`quantity`,`min_stock_threshold`);

--
-- Indexes for table `inventory_imports`
--
ALTER TABLE `inventory_imports`
  ADD PRIMARY KEY (`id`),
  ADD UNIQUE KEY `import_code` (`import_code`),
  ADD UNIQUE KEY `idempotency_key` (`idempotency_key`),
  ADD KEY `fk_import_user` (`created_by`),
  ADD KEY `idx_inventory_import_supplier` (`supplier_id`);

--
-- Indexes for table `inventory_import_items`
--
ALTER TABLE `inventory_import_items`
  ADD PRIMARY KEY (`id`),
  ADD KEY `fk_import_item_header` (`import_id`),
  ADD KEY `fk_import_item_variant` (`variant_id`);

--
-- Indexes for table `multi_inventory_item`
--
ALTER TABLE `multi_inventory_item`
  ADD PRIMARY KEY (`inventory_item_id`),
  ADD KEY `fk_salespoint_multi_inventory_product` (`product_product_id`);

--
-- Indexes for table `orders`
--
ALTER TABLE `orders`
  ADD PRIMARY KEY (`id`),
  ADD UNIQUE KEY `order_code` (`order_code`),
  ADD UNIQUE KEY `sepay_invoice` (`sepay_invoice`),
  ADD UNIQUE KEY `sepay_transaction_id` (`sepay_transaction_id`),
  ADD KEY `fk_order_seller` (`seller_id`),
  ADD KEY `idx_orders_channel_status_date` (`channel`,`status`,`created_at`),
  ADD KEY `idx_orders_customer` (`customer_id`);

--
-- Indexes for table `order_items`
--
ALTER TABLE `order_items`
  ADD PRIMARY KEY (`id`),
  ADD KEY `fk_order_item_order` (`order_id`),
  ADD KEY `fk_order_item_variant` (`variant_id`);

--
-- Indexes for table `order_support_messages`
--
ALTER TABLE `order_support_messages`
  ADD PRIMARY KEY (`id`),
  ADD KEY `fk_support_message_sender` (`sender_id`),
  ADD KEY `idx_support_messages_order` (`order_id`,`id`);

--
-- Indexes for table `product`
--
ALTER TABLE `product`
  ADD PRIMARY KEY (`product_id`),
  ADD UNIQUE KEY `sku` (`sku`);

--
-- Indexes for table `products`
--
ALTER TABLE `products`
  ADD PRIMARY KEY (`id`),
  ADD KEY `fk_product_brand` (`brand`),
  ADD KEY `idx_products_filter` (`sport_id`,`category`,`brand`,`is_active`),
  ADD KEY `idx_products_seller_active` (`seller_id`,`is_active`);

--
-- Indexes for table `product_categories`
--
ALTER TABLE `product_categories`
  ADD KEY `fk_salespoint_category_product` (`product_product_id`);

--
-- Indexes for table `product_reviews`
--
ALTER TABLE `product_reviews`
  ADD PRIMARY KEY (`id`),
  ADD UNIQUE KEY `uk_review_order_product` (`order_id`,`product_id`),
  ADD KEY `fk_review_user` (`user_id`),
  ADD KEY `idx_review_product` (`product_id`,`created_at`);

--
-- Indexes for table `product_variants`
--
ALTER TABLE `product_variants`
  ADD PRIMARY KEY (`id`),
  ADD UNIQUE KEY `sku` (`sku`),
  ADD UNIQUE KEY `uk_product_size` (`product_id`,`size_label`),
  ADD UNIQUE KEY `salespoint_product_id` (`salespoint_product_id`);

--
-- Indexes for table `sepay_checkout_sessions`
--
ALTER TABLE `sepay_checkout_sessions`
  ADD PRIMARY KEY (`invoice`);

--
-- Indexes for table `sports`
--
ALTER TABLE `sports`
  ADD PRIMARY KEY (`id`),
  ADD UNIQUE KEY `name` (`name`);

--
-- Indexes for table `sport_products`
--
ALTER TABLE `sport_products`
  ADD PRIMARY KEY (`id`);

--
-- Indexes for table `suppliers`
--
ALTER TABLE `suppliers`
  ADD PRIMARY KEY (`id`),
  ADD UNIQUE KEY `name` (`name`);

--
-- Indexes for table `supplier_products`
--
ALTER TABLE `supplier_products`
  ADD PRIMARY KEY (`id`),
  ADD UNIQUE KEY `uk_supplier_product` (`supplier_id`,`product_id`),
  ADD KEY `idx_supplier_products_product` (`product_id`);

--
-- Indexes for table `unique_inventory_item`
--
ALTER TABLE `unique_inventory_item`
  ADD PRIMARY KEY (`inventory_item_id`),
  ADD UNIQUE KEY `product_product_id` (`product_product_id`);

--
-- Indexes for table `users`
--
ALTER TABLE `users`
  ADD PRIMARY KEY (`id`),
  ADD UNIQUE KEY `username` (`username`),
  ADD UNIQUE KEY `email` (`email`);

--
-- AUTO_INCREMENT for dumped tables
--

--
-- AUTO_INCREMENT for table `brands`
--
ALTER TABLE `brands`
  MODIFY `id` bigint(20) NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=64;

--
-- AUTO_INCREMENT for table `carts`
--
ALTER TABLE `carts`
  MODIFY `id` bigint(20) NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=13;

--
-- AUTO_INCREMENT for table `cart_items`
--
ALTER TABLE `cart_items`
  MODIFY `id` bigint(20) NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=38;

--
-- AUTO_INCREMENT for table `categories`
--
ALTER TABLE `categories`
  MODIFY `id` bigint(20) NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=6;

--
-- AUTO_INCREMENT for table `customers`
--
ALTER TABLE `customers`
  MODIFY `id` bigint(20) NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=14;

--
-- AUTO_INCREMENT for table `inventory`
--
ALTER TABLE `inventory`
  MODIFY `id` bigint(20) NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=37;

--
-- AUTO_INCREMENT for table `inventory_imports`
--
ALTER TABLE `inventory_imports`
  MODIFY `id` bigint(20) NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=17;

--
-- AUTO_INCREMENT for table `inventory_import_items`
--
ALTER TABLE `inventory_import_items`
  MODIFY `id` bigint(20) NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=23;

--
-- AUTO_INCREMENT for table `orders`
--
ALTER TABLE `orders`
  MODIFY `id` bigint(20) NOT NULL AUTO_INCREMENT;

--
-- AUTO_INCREMENT for table `order_items`
--
ALTER TABLE `order_items`
  MODIFY `id` bigint(20) NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=64;

--
-- AUTO_INCREMENT for table `order_support_messages`
--
ALTER TABLE `order_support_messages`
  MODIFY `id` bigint(20) NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=13;

--
-- AUTO_INCREMENT for table `products`
--
ALTER TABLE `products`
  MODIFY `id` bigint(20) NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=23;

--
-- AUTO_INCREMENT for table `product_reviews`
--
ALTER TABLE `product_reviews`
  MODIFY `id` bigint(20) NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=16;

--
-- AUTO_INCREMENT for table `product_variants`
--
ALTER TABLE `product_variants`
  MODIFY `id` bigint(20) NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=37;

--
-- AUTO_INCREMENT for table `sports`
--
ALTER TABLE `sports`
  MODIFY `id` bigint(20) NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=26;

--
-- AUTO_INCREMENT for table `sport_products`
--
ALTER TABLE `sport_products`
  MODIFY `id` bigint(20) NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=5;

--
-- AUTO_INCREMENT for table `suppliers`
--
ALTER TABLE `suppliers`
  MODIFY `id` bigint(20) NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=8;

--
-- AUTO_INCREMENT for table `supplier_products`
--
ALTER TABLE `supplier_products`
  MODIFY `id` bigint(20) NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=23;

--
-- AUTO_INCREMENT for table `users`
--
ALTER TABLE `users`
  MODIFY `id` bigint(20) NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=20;

--
-- Constraints for dumped tables
--

--
-- Constraints for table `carts`
--
ALTER TABLE `carts`
  ADD CONSTRAINT `fk_cart_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE;

--
-- Constraints for table `cart_items`
--
ALTER TABLE `cart_items`
  ADD CONSTRAINT `fk_cart_item_cart` FOREIGN KEY (`cart_id`) REFERENCES `carts` (`id`) ON DELETE CASCADE,
  ADD CONSTRAINT `fk_cart_item_variant` FOREIGN KEY (`variant_id`) REFERENCES `product_variants` (`id`) ON DELETE CASCADE;

--
-- Constraints for table `customers`
--
ALTER TABLE `customers`
  ADD CONSTRAINT `fk_customer_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE SET NULL;

--
-- Constraints for table `favorite_products`
--
ALTER TABLE `favorite_products`
  ADD CONSTRAINT `fk_favorite_product` FOREIGN KEY (`product_id`) REFERENCES `products` (`id`) ON DELETE CASCADE,
  ADD CONSTRAINT `fk_favorite_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE;

--
-- Constraints for table `inventory`
--
ALTER TABLE `inventory`
  ADD CONSTRAINT `fk_inventory_variant` FOREIGN KEY (`variant_id`) REFERENCES `product_variants` (`id`) ON DELETE CASCADE;

--
-- Constraints for table `inventory_imports`
--
ALTER TABLE `inventory_imports`
  ADD CONSTRAINT `fk_import_supplier` FOREIGN KEY (`supplier_id`) REFERENCES `suppliers` (`id`) ON DELETE SET NULL,
  ADD CONSTRAINT `fk_import_user` FOREIGN KEY (`created_by`) REFERENCES `users` (`id`);

--
-- Constraints for table `inventory_import_items`
--
ALTER TABLE `inventory_import_items`
  ADD CONSTRAINT `fk_import_item_header` FOREIGN KEY (`import_id`) REFERENCES `inventory_imports` (`id`) ON DELETE CASCADE,
  ADD CONSTRAINT `fk_import_item_variant` FOREIGN KEY (`variant_id`) REFERENCES `product_variants` (`id`);

--
-- Constraints for table `multi_inventory_item`
--
ALTER TABLE `multi_inventory_item`
  ADD CONSTRAINT `fk_salespoint_multi_inventory_product` FOREIGN KEY (`product_product_id`) REFERENCES `product` (`product_id`);

--
-- Constraints for table `orders`
--
ALTER TABLE `orders`
  ADD CONSTRAINT `fk_order_customer` FOREIGN KEY (`customer_id`) REFERENCES `customers` (`id`) ON DELETE SET NULL,
  ADD CONSTRAINT `fk_order_seller` FOREIGN KEY (`seller_id`) REFERENCES `users` (`id`) ON DELETE SET NULL;

--
-- Constraints for table `order_items`
--
ALTER TABLE `order_items`
  ADD CONSTRAINT `fk_order_item_order` FOREIGN KEY (`order_id`) REFERENCES `orders` (`id`) ON DELETE CASCADE,
  ADD CONSTRAINT `fk_order_item_variant` FOREIGN KEY (`variant_id`) REFERENCES `product_variants` (`id`);

--
-- Constraints for table `order_support_messages`
--
ALTER TABLE `order_support_messages`
  ADD CONSTRAINT `fk_support_message_order` FOREIGN KEY (`order_id`) REFERENCES `orders` (`id`) ON DELETE CASCADE,
  ADD CONSTRAINT `fk_support_message_sender` FOREIGN KEY (`sender_id`) REFERENCES `users` (`id`) ON DELETE SET NULL;

--
-- Constraints for table `products`
--
ALTER TABLE `products`
  ADD CONSTRAINT `fk_product_brand` FOREIGN KEY (`brand`) REFERENCES `brands` (`name`) ON UPDATE CASCADE,
  ADD CONSTRAINT `fk_product_seller` FOREIGN KEY (`seller_id`) REFERENCES `users` (`id`) ON DELETE SET NULL,
  ADD CONSTRAINT `fk_product_sport` FOREIGN KEY (`sport_id`) REFERENCES `sports` (`id`);

--
-- Constraints for table `product_categories`
--
ALTER TABLE `product_categories`
  ADD CONSTRAINT `fk_salespoint_category_product` FOREIGN KEY (`product_product_id`) REFERENCES `product` (`product_id`);

--
-- Constraints for table `product_reviews`
--
ALTER TABLE `product_reviews`
  ADD CONSTRAINT `fk_review_order` FOREIGN KEY (`order_id`) REFERENCES `orders` (`id`) ON DELETE CASCADE,
  ADD CONSTRAINT `fk_review_product` FOREIGN KEY (`product_id`) REFERENCES `products` (`id`) ON DELETE CASCADE,
  ADD CONSTRAINT `fk_review_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE;

--
-- Constraints for table `product_variants`
--
ALTER TABLE `product_variants`
  ADD CONSTRAINT `fk_variant_product` FOREIGN KEY (`product_id`) REFERENCES `products` (`id`) ON DELETE CASCADE;

--
-- Constraints for table `supplier_products`
--
ALTER TABLE `supplier_products`
  ADD CONSTRAINT `fk_supplier_product_product` FOREIGN KEY (`product_id`) REFERENCES `products` (`id`) ON DELETE CASCADE,
  ADD CONSTRAINT `fk_supplier_product_supplier` FOREIGN KEY (`supplier_id`) REFERENCES `suppliers` (`id`) ON DELETE CASCADE;

--
-- Constraints for table `unique_inventory_item`
--
ALTER TABLE `unique_inventory_item`
  ADD CONSTRAINT `fk_salespoint_unique_inventory_product` FOREIGN KEY (`product_product_id`) REFERENCES `product` (`product_id`);
COMMIT;

/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;

-- Salespoint Catalog/UniqueInventory normalization for every variant.
-- Run against the existing sport_store database after its current schema/data is loaded.
-- Backfills all application variants into Salespoint Catalog and UniqueInventory.
-- It never modifies multi_inventory_item; unique_inventory_item remains canonical.
USE sport_store;

DROP PROCEDURE IF EXISTS migrate_salespoint_catalog_inventory;
DELIMITER $$
CREATE PROCEDURE migrate_salespoint_catalog_inventory()
BEGIN
    DECLARE variant_count INT DEFAULT 0;
    DECLARE unmapped_variants INT DEFAULT 0;
    DECLARE products_without_variants INT DEFAULT 0;
    DECLARE invalid_inventory_items INT DEFAULT 0;

    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        RESIGNAL;
    END;

    SELECT COUNT(*) INTO variant_count FROM product_variants;
    IF variant_count = 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'No product variants found; no migration changes were applied.';
    END IF;

    SELECT COUNT(*) INTO products_without_variants
    FROM products p
    WHERE NOT EXISTS (
        SELECT 1 FROM product_variants v WHERE v.product_id = p.id
    );

    IF products_without_variants > 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Found products without variants; each product needs a Salespoint Catalog item before migration.';
    END IF;

    START TRANSACTION;

    -- Repair the Salespoint representation of every existing SKU.
    UPDATE product sp
    JOIN product_variants v ON v.sku = sp.sku
    JOIN products p ON p.id = v.product_id
    JOIN sports s ON s.id = p.sport_id
    SET sp.dtype = 'SportCatalogItem',
        sp.metric = 4,
        sp.name = p.name,
        sp.price = CONCAT(
            'VND ',
            CAST(ROUND(
                CASE WHEN p.seller_id IS NULL THEN p.base_price * 1.02
                     ELSE COALESCE(v.price_override, p.base_price)
                END,
                2
            ) AS CHAR)
        ),
        sp.brand = p.brand,
        sp.product_type = p.category,
        sp.size_label = v.size_label,
        sp.sku = v.sku,
        sp.sport = s.name
    WHERE sp.sku = v.sku;

    -- Create a Salespoint Catalog item for variants whose legacy dump had no item.
    INSERT INTO product (
        dtype, product_id, metric, name, price, brand, product_type, size_label, sku, sport
    )
    SELECT
        'SportCatalogItem',
        UUID(),
        4,
        p.name,
        CONCAT(
            'VND ',
            CAST(ROUND(
                CASE WHEN p.seller_id IS NULL THEN p.base_price * 1.02
                     ELSE COALESCE(v.price_override, p.base_price)
                END,
                2
            ) AS CHAR)
        ),
        p.brand,
        p.category,
        v.size_label,
        v.sku,
        s.name
    FROM product_variants v
    JOIN products p ON p.id = v.product_id
    JOIN sports s ON s.id = p.sport_id
    WHERE NOT EXISTS (
        SELECT 1 FROM product sp WHERE sp.sku = v.sku
    );

    -- Link every variant to the matching Salespoint Catalog item.
    UPDATE product_variants v
    JOIN product sp ON sp.sku = v.sku
    SET v.salespoint_product_id = sp.product_id
    WHERE sp.dtype = 'SportCatalogItem';

    -- Rebuild category metadata for every mapped variant.
    INSERT INTO product_categories (product_product_id, categories)
    SELECT DISTINCT desired.product_product_id, desired.categories
    FROM (
        SELECT v.salespoint_product_id AS product_product_id, p.category AS categories
        FROM product_variants v
        JOIN products p ON p.id = v.product_id
        WHERE v.salespoint_product_id IS NOT NULL
        UNION ALL
        SELECT v.salespoint_product_id, s.name
        FROM product_variants v
        JOIN products p ON p.id = v.product_id
        JOIN sports s ON s.id = p.sport_id
        WHERE v.salespoint_product_id IS NOT NULL
        UNION ALL
        SELECT v.salespoint_product_id, p.brand
        FROM product_variants v
        JOIN products p ON p.id = v.product_id
        WHERE v.salespoint_product_id IS NOT NULL
    ) desired
    WHERE desired.categories IS NOT NULL
      AND TRIM(desired.categories) <> ''
      AND NOT EXISTS (
          SELECT 1
          FROM product_categories existing_category
          WHERE existing_category.product_product_id = desired.product_product_id
            AND existing_category.categories = desired.categories
      );

    -- Preserve existing UniqueInventory stock, or seed from inventory mirror for legacy rows.
    INSERT INTO unique_inventory_item (
        inventory_item_id, quantity_amount, quantity_metric, product_product_id
    )
    SELECT
        UUID(),
        COALESCE(existing_inventory.quantity_amount, COALESCE(mirror.quantity, 0)),
        4,
        v.salespoint_product_id
    FROM product_variants v
    LEFT JOIN inventory mirror ON mirror.variant_id = v.id
    LEFT JOIN unique_inventory_item existing_inventory
        ON existing_inventory.product_product_id = v.salespoint_product_id
    WHERE v.salespoint_product_id IS NOT NULL
      AND NOT EXISTS (
          SELECT 1
          FROM unique_inventory_item i
          WHERE i.product_product_id = v.salespoint_product_id
      );

    SELECT COUNT(*) INTO invalid_inventory_items
    FROM product_variants v
    LEFT JOIN product p ON p.product_id = v.salespoint_product_id
    LEFT JOIN unique_inventory_item i ON i.product_product_id = p.product_id
    WHERE v.salespoint_product_id IS NULL
       OR TRIM(v.salespoint_product_id) = ''
       OR p.product_id IS NULL
       OR p.dtype IS NULL
       OR p.dtype <> 'SportCatalogItem'
       OR p.sku IS NULL
       OR p.sku <> v.sku
       OR i.inventory_item_id IS NULL
       OR i.quantity_amount IS NULL
       OR i.quantity_metric IS NULL
       OR i.quantity_metric <> 4
       OR i.quantity_amount < 0
       OR i.quantity_amount > 2147483647
       OR i.quantity_amount <> ROUND(i.quantity_amount, 0);

    IF invalid_inventory_items > 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Catalog/UniqueInventory still contains invalid rows; migration changes were rolled back.';
    END IF;

    -- Keep inventory as a mirror and preserve its minimum-stock threshold.
    INSERT INTO inventory (variant_id, quantity, min_stock_threshold)
    SELECT v.id, CAST(i.quantity_amount AS SIGNED), 5
    FROM product_variants v
    JOIN unique_inventory_item i ON i.product_product_id = v.salespoint_product_id
    LEFT JOIN inventory mirror ON mirror.variant_id = v.id
    WHERE mirror.id IS NULL;

    UPDATE inventory mirror
    JOIN product_variants v ON v.id = mirror.variant_id
    JOIN unique_inventory_item i ON i.product_product_id = v.salespoint_product_id
    SET mirror.quantity = CAST(i.quantity_amount AS SIGNED);

    SELECT COUNT(*) INTO unmapped_variants
    FROM product_variants
    WHERE salespoint_product_id IS NULL OR TRIM(salespoint_product_id) = '';

    IF unmapped_variants > 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Unmapped variants remain after backfill; migration changes were rolled back.';
    END IF;

    COMMIT;
END$$
DELIMITER ;

CALL migrate_salespoint_catalog_inventory();
DROP PROCEDURE IF EXISTS migrate_salespoint_catalog_inventory;

ALTER TABLE product_variants
    MODIFY salespoint_product_id VARCHAR(64) NOT NULL;

DROP TABLE IF EXISTS sport_products;

SELECT
    v.id AS variant_id,
    v.sku,
    v.salespoint_product_id,
    i.quantity_amount AS salespoint_stock,
    i.quantity_metric
FROM product_variants v
JOIN unique_inventory_item i ON i.product_product_id = v.salespoint_product_id
ORDER BY v.id;
