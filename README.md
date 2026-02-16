# 🌐 IPAM — IP Address Management System

> Think of it as a **phonebook for computers** 📞💻 — but instead of phone numbers, it manages **IP addresses** across your network.

A full-stack IP Address Management system built with **Spring Boot 3**, **PostgreSQL**, and a **local AI Assistant** powered by Ollama. It lets you create network groups (subnets), assign addresses to devices, search across your infrastructure, and track every change in an audit trail.

> **Internship Technical Assessment — Evolving Systems Ltd**
> Project Option 1 | Phases 1–3 Complete + AI Integration

---

## ✨ Features at a Glance

| Feature | What it does |
|---------|-------------|
| **Subnet Management** | Create, edit, delete network groups (e.g. `192.168.1.0/24`) with CIDR validation & overlap detection |
| **IP Allocation** | Assign the next available IP, a specific IP, or bulk-allocate — with conflict prevention |
| **Utilization Dashboard** | See how full each subnet is at a glance, with live stats |
| **Search & Lookup** | Find any device by hostname, MAC address, owner, or reverse-lookup an IP |
| **Audit Trail** | Immutable history of every action — with JSON/CSV export |
| **🤖 AI Assistant** | Ask questions in plain English like _"Show me all subnets"_ — runs 100% locally, no data leaves your machine |

---

## 🛠️ Tech Stack

| Layer | Technology |
|-------|------------|
| Backend | Java 17, Spring Boot 3.2.2 |
| Database | PostgreSQL 14+ |
| Frontend | HTML5, CSS3 (Dark Theme), Vanilla JS |
| AI / LLM | Ollama (Local) |
| API Docs | Springdoc OpenAPI (Swagger UI) |
| Build | Maven |

---

## 📥 How to Download

### Option 1: Clone with Git
```bash
git clone https://github.com/yourusername/ipam-system.git
cd ipam-system
```

### Option 2: Download ZIP
1. Go to the GitHub repo page.
2. Click the green **"Code"** button → **"Download ZIP"**.
3. Extract the ZIP and open a terminal inside the `ipam-system` folder.

---

## ⚡ Step-by-Step Installation

### Step 1: Install Prerequisites

Make sure you have these installed on your computer:

| Tool | Version | How to check | Install guide |
|------|---------|-------------|---------------|
| **Java** | 17+ | `java -version` | [adoptium.net](https://adoptium.net) |
| **PostgreSQL** | 12+ | `psql --version` | [postgresql.org/download](https://www.postgresql.org/download/) |
| **Maven** | 3.8+ | `mvn -version` | [maven.apache.org](https://maven.apache.org/install.html) |

### Step 2: Create the Database

Open your terminal and run:

```bash
sudo -u postgres psql -c "CREATE DATABASE ipam_db;"
```

> 💡 This creates a storage space called `ipam_db` where all data will be saved.

### Step 3: Set Your Database Password

Open the file `src/main/resources/application.properties` and change this line to your PostgreSQL password:

```properties
spring.datasource.password=YOUR_PASSWORD_HERE
```

### Step 4: Build the Project

```bash
./mvnw clean install
```

> This compiles the code and downloads all required libraries. It may take 1–2 minutes the first time.

---

## 🏃 How to Run

Start the application:

```bash
./mvnw spring-boot:run
```

Wait until you see this message:
```
Started IpamApplication in X.XX seconds
```

🎉 **That means it's running!**

Now open your browser and go to:

| Page | URL |
|------|-----|
| **Dashboard** (Main UI) | [http://localhost:8080](http://localhost:8080) |
| **Swagger API Docs** | [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html) |

---

## 🤖 AI Assistant Setup (Optional)

The AI Assistant runs **locally** on your machine — no data is sent to the internet.

### 1. Install Ollama
```bash
curl -fsSL https://ollama.com/install.sh | sh
```

### 2. Pull a Model
```bash
ollama pull llama3
```

### 3. (Optional) Create the Custom IPAM Model
```bash
ollama create ipam-guard -f ipam-assistant.Modelfile
```

Once Ollama is running, click **"AI Assistant"** in the sidebar and start chatting! 💬

---

## 🧪 Running Tests

```bash
./mvnw test
```

Tests cover CIDR math, subnet operations, IP allocation, and conflict detection.

---

## 📂 Project Structure

```
ipam-system/
├── src/main/java/com/ipam/
│   ├── controller/      # REST API endpoints + AI controller
│   ├── service/         # Business logic (subnets, IPs, AI)
│   ├── repository/      # Database access (JPA)
│   ├── model/           # Database entities
│   ├── dto/             # Request/response objects
│   ├── exception/       # Error handling
│   └── util/            # CIDR calculator
├── src/main/resources/
│   ├── static/          # Frontend (HTML, CSS, JS)
│   └── application.properties
├── src/test/            # Unit tests
├── pom.xml              # Dependencies
└── README.md            # You are here! 👋
```

---

## 📡 API Quick Reference

| Action | Method | Endpoint |
|--------|--------|----------|
| Create subnet | `POST` | `/api/subnets` |
| List subnets | `GET` | `/api/subnets` |
| Allocate IP | `POST` | `/api/subnets/{id}/ips/allocate` |
| Release IP | `DELETE` | `/api/ips/{id}/release` |
| Search IPs | `GET` | `/api/search/ips?hostname=web` |
| Audit history | `GET` | `/api/history` |
| Export CSV | `GET` | `/api/history/export/csv` |
| AI Chat | `POST` | `/api/ai/chat` |

> 📖 Full interactive docs at [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)

---

## 📄 License

This project was built as part of the **Evolving Systems** internship technical assessment. Open-source under the MIT License.
