/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */

/**
 *
 * @author acer
 */
public class Nav {
    public static void go(javax.swing.JFrame from, javax.swing.JFrame to) {
        to.setLocationRelativeTo(from);
        to.setVisible(true);
        from.dispose();
    }
    public static void logout(javax.swing.JFrame from) {
        Session.userId = 0;
        Session.locationId = 0;
        Session.campus = null;
        Session.role = null;
        Session.fullName = null;
        go(from, new Login());
    }
}
