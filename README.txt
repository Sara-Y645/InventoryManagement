#  Inventory Management System

A simple Java-based Inventory Management System** with MySQL database connectivity, developed using HttpServer, Servlet-style routing, and a modern HTML/CSS/JavaScript frontend.  
This system allows users to add, view, and delete products dynamically with live updates from the database.

---

##  Features
- Add new products with name, quantity, and price  
- View product list dynamically  
- Delete products instantly  
- Integrated MySQL database connection  
- HTML + CSS + JavaScript frontend  
- Clean and responsive UI  

---

---

##  Setup Instructions

### 1. Database Setup

CREATE DATABASE inventorydb;
USE inventorydb;

CREATE TABLE products (
  id INT PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(100),
  quantity INT,
  price DOUBLE
);

private static final String URL = "jdbc:mysql://localhost:3306/inventorydb";
private static final String USER = "root";
private static final String PASSWORD = "your_password";

# Compile all Java files
javac -cp .:mysql-connector-j-9.5.0.jar *.java

# Run the application
java -cp .:mysql-connector-j-9.5.0.jar Main

### the service will be available in
http://localhost:8085
