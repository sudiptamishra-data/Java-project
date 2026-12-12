
FROM eclipse-temurin:21-jdk

WORKDIR /app

# Copy Java backend
COPY backend/ ./backend/

# Copy website frontend
COPY frontend/ ./frontend/

# Copy CSV data
COPY data/ ./data/

# Compile all Java files
RUN mkdir -p out && \
    javac --add-modules jdk.httpserver -d out backend/*.java

# Render assigns the PORT environment variable
EXPOSE 8080

# Start the Java server
CMD ["java", "--add-modules", "jdk.httpserver", "-cp", "out", "PayrollServer"]
