package universitylogisticssystem;

import java.util.ArrayList;
import java.util.Scanner;

public class UniversityLogisticSystem {

    // List where all supplies will be stored
    static ArrayList<Supply> supplies = new ArrayList<>();

    static Scanner input = new Scanner(System.in);

    public static void main(String[] args) {

        int choice;

        do {
            System.out.println("\n======================================");
            System.out.println("   UNIVERSITY LOGISTICS TRACKING");
            System.out.println("======================================");
            System.out.println("1. Add Supply");
            System.out.println("2. View Supplies");
            System.out.println("3. Search Supply");
            System.out.println("4. Exit");
            System.out.println("======================================");

            System.out.print("Enter your choice: ");
            choice = input.nextInt();
            input.nextLine();

            switch (choice) {

                case 1:
                    addSupply();
                    break;

                case 2:
                    viewSupplies();
                    break;

                case 3:
                    searchSupply();
                    break;

                case 4:
                    System.out.println("\nThank you for using the system!");
                    break;

                default:
                    System.out.println("\nInvalid choice. Please try again.");
            }

        } while (choice != 4);
    }

    // Method for adding a supply
    public static void addSupply() {

        System.out.println("\n========== ADD SUPPLY ==========");

        System.out.print("Enter Supply ID: ");
        String supplyId = input.nextLine();

        System.out.print("Enter Supply Name: ");
        String supplyName = input.nextLine();

        System.out.print("Enter Category: ");
        String category = input.nextLine();

        System.out.print("Enter Quantity: ");
        int quantity = input.nextInt();
        input.nextLine();

        System.out.print("Enter Unit: ");
        String unit = input.nextLine();

        System.out.print("Enter Location: ");
        String location = input.nextLine();

        Supply newSupply = new Supply(
                supplyId,
                supplyName,
                category,
                quantity,
                unit,
                location
        );

        supplies.add(newSupply);

        System.out.println("\nSupply successfully added!");
    }

    // Method for displaying all supplies
    public static void viewSupplies() {

        System.out.println("\n========== SUPPLY INVENTORY ==========");

        if (supplies.isEmpty()) {
            System.out.println("No supplies have been added yet.");
            return;
        }

        for (Supply supply : supplies) {

            System.out.println("--------------------------------------");
            System.out.println("Supply ID: " + supply.supplyId);
            System.out.println("Supply Name: " + supply.supplyName);
            System.out.println("Category: " + supply.category);
            System.out.println("Quantity: " + supply.quantity);
            System.out.println("Unit: " + supply.unit);
            System.out.println("Location: " + supply.location);
        }

        System.out.println("--------------------------------------");
    }

    // Method for searching a supply
    public static void searchSupply() {

        System.out.println("\n========== SEARCH SUPPLY ==========");

        System.out.print("Enter supply name: ");
        String search = input.nextLine();

        boolean found = false;

        for (Supply supply : supplies) {

            if (supply.supplyName.equalsIgnoreCase(search)) {

                System.out.println("\nSupply Found!");
                System.out.println("Supply ID: " + supply.supplyId);
                System.out.println("Supply Name: " + supply.supplyName);
                System.out.println("Category: " + supply.category);
                System.out.println("Quantity: " + supply.quantity);
                System.out.println("Unit: " + supply.unit);
                System.out.println("Location: " + supply.location);

                found = true;
            }
        }

        if (!found) {
            System.out.println("\nSupply not found.");
        }
    }

    // Supply class
    static class Supply {

        String supplyId;
        String supplyName;
        String category;
        int quantity;
        String unit;
        String location;

        public Supply(
                String supplyId,
                String supplyName,
                String category,
                int quantity,
                String unit,
                String location) {

            this.supplyId = supplyId;
            this.supplyName = supplyName;
            this.category = category;
            this.quantity = quantity;
            this.unit = unit;
            this.location = location;
        }
    }
}