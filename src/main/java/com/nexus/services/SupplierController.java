package com.nexus.services;

import java.util.ArrayList;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.nexus.models.Manager;
import com.nexus.models.Supplier;
import com.nexus.persistence.DataStoreUnavailableException;
import com.nexus.persistence.FirestoreGateway;

@RestController
@RequestMapping("/api/suppliers")
public class SupplierController {

    @GetMapping("/list")
    public List<Supplier> listSuppliers() {
        List<Supplier> out = new ArrayList<>();
        // ADR-003: timeout + one retry; if Firestore is down this throws and the API answers 503.
        var docs = FirestoreGateway.getInstance()
                .call("list suppliers", db -> db.collection("suppliers").get())
                .getDocuments();
        try {

            Manager current = SessionManager.getInstance().getCurrentManager();
            String section = (current == null) ? "" : current.getSection();

            for (var d : docs) {
                Supplier s = d.toObject(Supplier.class);
                if (section == null || section.isBlank()) continue;
                if (section.equalsIgnoreCase("All") || section.equalsIgnoreCase(s.getBranch())) {
                    out.add(s);
                }
            }
        } catch (Exception e) {
            System.err.println("Error fetching suppliers: " + e.getMessage());
        }
        return out;
    }

    @PostMapping("/create")
    public String createSupplier(@RequestBody Supplier s) {
        if (s.getId() == null || s.getId().isBlank()) return "BAD_REQUEST";
        try {
            FirestoreGateway.getInstance()
                    .call("create supplier " + s.getId(), db -> db.collection("suppliers").document(s.getId()).set(s));
            return "OK";
        } catch (DataStoreUnavailableException e) {
            throw e; // answered as 503 by ApiErrorHandler
        } catch (Exception e) {
            System.err.println("Error creating supplier: " + e.getMessage());
            return "ERROR";
        }
    }
}
