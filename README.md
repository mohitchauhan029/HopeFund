
# HopeFund – NGO Crowdfunding Platform

HopeFund is a web-based NGO crowdfunding platform developed using Spring Boot, Thymeleaf, and MySQL. It connects NGOs with donors and helps NGOs raise funds for social causes through online campaigns.

## Project Overview

HopeFund provides a platform where NGOs can register, create fundraising campaigns, and receive donations from users. Donors can explore campaigns, contribute funds, and track their donation history.

The platform also includes an Admin Panel to manage users and verify NGO registrations.

## Features

- Donor and NGO Registration & Login
- Secure Password Management
- NGO Document Verification
- Admin Panel for NGO Verification
- Create, Edit and Manage Campaigns
- Campaign Images
- Campaign Details and Donation Progress
- Online Donations using Razorpay Test Mode
- Donor Dashboard
- Donation History
- Digital Donation Receipt
- Responsive User Interface

## Technologies Used

### Backend
- Java
- Spring Boot
- Spring MVC
- Spring Data JPA
- Hibernate

### Frontend
- HTML
- CSS
- Thymeleaf

### Database
- MySQL

### Payment Integration
- Razorpay (Test Mode)

### Development Tools
- IntelliJ IDEA
- Maven
- XAMPP
- Git & GitHub

## User Roles

### Donor
- Register and Login
- Browse fundraising campaigns
- Donate to campaigns
- View donation history
- Access donation receipts

### NGO
- Register as an NGO
- Submit verification documents
- Create fundraising campaigns after verification
- Manage campaigns

### Admin
- Admin Login
- View registered NGOs
- Verify or reject NGO applications
- Manage platform verification

## Project Structure

```text
ngo-crowdfunding/
├── src/
│   ├── main/
│   │   ├── java/NGO/Crowdfunding/
│   │   │   ├── config/
│   │   │   ├── controller/
│   │   │   ├── entity/
│   │   │   └── repository/
│   │   └── resources/
│   │       ├── static/images/
│   │       ├── templates/
│   │       └── application.properties
│   └── test/
├── pom.xml
└── mvnw
```

## Installation and Setup

### Prerequisites
- Java JDK
- IntelliJ IDEA
- XAMPP (MySQL)
- Git

### Steps

1. Clone the repository:

```bash
git clone https://github.com/mohitchauhan029/HopeFund.git
```

2. Open the project in IntelliJ IDEA.

3. Start MySQL from XAMPP.

4. Create a MySQL database named:

```sql
CREATE DATABASE ngo_crowdfunding_new;
```

5. Configure database and environment variables in `application.properties`.

6. Set the required environment variables for Admin login and Razorpay Test Mode.

7. Run the Spring Boot main application:

```text
NgoCrowdfundingApplication.java
```

8. Open the application in your browser:

```text
http://localhost:8080
```

## Payment Integration

HopeFund integrates Razorpay in Test Mode for donation payment testing.

Test Mode is intended for testing payment workflows and does not process real payments.

## Future Enhancements

- Live Online Deployment
- Real Payment Integration
- Enhanced Security
- Additional NGO and Donor Features

## Developed By

HopeFund – NGO Crowdfunding Platform

B.Tech Computer Science and Engineering Project

GitHub: https://github.com/mohitchauhan029/HopeFund
```
