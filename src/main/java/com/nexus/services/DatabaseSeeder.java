package com.nexus.services;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;

import com.nexus.models.Manager;
import com.nexus.models.Product;
import com.nexus.models.Supplier;
import com.nexus.persistence.FirestoreGateway;

public class DatabaseSeeder {
    public static void uploadManagers() {
        FirestoreGateway gateway = FirestoreGateway.getInstance();

        try {
            InputStream is = DatabaseSeeder.class.getClassLoader().getResourceAsStream("managers.csv");
            if (is == null) {
                System.err.println("Seeding Failed: managers.csv not found");
                return;
            }

            BufferedReader br = new BufferedReader(new InputStreamReader(is));
            br.readLine();

            String line;
            while ((line = br.readLine()) != null) {
                String[] data = line.split(",");
                // 4th column: BCrypt password hash (ADR-004)
                String passwordHash = data.length > 3 ? data[3].trim() : null;
                Manager manager = new Manager(data[0], data[1], data[2], passwordHash);
                gateway.call("seed managers " + manager.getId(), db -> db.collection("managers").document(manager.getId()).set(manager));
                System.out.println("Cloud Sync SUCCESS: Manager " + manager.getId());
            }
            System.out.println(">>> ALL MANAGERS UPLOADED TO FIREBASE <<<");
        } catch (Exception e) {
            System.err.println("Manager seeding failed: " + e.getMessage());
        }
    }

    public static void uploadInventory() {
        FirestoreGateway gateway = FirestoreGateway.getInstance();
        
        try {
            // Locate the file you just created in the resources folder
            InputStream is = DatabaseSeeder.class.getClassLoader().getResourceAsStream("inventory.csv");
            BufferedReader br = new BufferedReader(new InputStreamReader(is));

            br.readLine(); // Skip the first line (the headers: id, name, etc.)
            String line;

            while ((line = br.readLine()) != null) {
                String[] data = line.split(",");
                
                // Create a Product object using the data from the CSV row
                // Expecting extra columns: supplierId, supplierName at positions 8 and 9
                String supplierId = data.length > 8 ? data[8] : "";
                String supplierName = data.length > 9 ? data[9] : "";

                Product p = new Product(
                    data[0], data[1], data[2], 
                    Double.parseDouble(data[3]), 
                    Integer.parseInt(data[4]), 
                    Integer.parseInt(data[5]), 
                    data[6], data[7], supplierId, supplierName
                );

                // Push to Firebase! 
                // We use the ID from the CSV as the document name
                gateway.call("seed inventory " + p.getId(), db -> db.collection("inventory").document(p.getId()).set(p));
                System.out.println("Cloud Sync SUCCESS: " + p.getName());
            }
            System.out.println(">>> ALL DATA UPLOADED TO FIREBASE <<<");
        } catch (Exception e) {
            System.err.println("Seeding Failed: " + e.getMessage());
        }
    }

    public static void uploadSuppliers() {
        FirestoreGateway gateway = FirestoreGateway.getInstance();

        try {
            InputStream is = DatabaseSeeder.class.getClassLoader().getResourceAsStream("suppliers.csv");
            if (is == null) {
                System.err.println("Seeding Failed: suppliers.csv not found");
                return;
            }

            BufferedReader br = new BufferedReader(new InputStreamReader(is));
            br.readLine();

            String line;
            while ((line = br.readLine()) != null) {
                String[] data = line.split(",");
                Supplier s = new Supplier(data[0], data[1], data[2], data[3], data[4]);
                gateway.call("seed suppliers " + s.getId(), db -> db.collection("suppliers").document(s.getId()).set(s));
                System.out.println("Cloud Sync SUCCESS: Supplier " + s.getId());
            }
            System.out.println(">>> ALL SUPPLIERS UPLOADED TO FIREBASE <<<");
        } catch (Exception e) {
            System.err.println("Supplier seeding failed: " + e.getMessage());
        }
    }
}