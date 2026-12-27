

package com.cs360.inventorymanagement;

/*
Imports core Android OS frameworks
 */
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;

/*
MainActivity class and inherits (extends) from AppCompatActivity, giving the window
access to modern Android layout management and action bar sub-systems
 */
public class MainActivity extends AppCompatActivity {
    /*
    Overrides the activity's main initialization point (onCreate). It calls up to the
    system parent (superCreate) to configure the standard baseline window layer, then
    binds clean visual portrait layout box canvas
     */
    @Override
    public void onCreate(Bundle savedInstanceState){
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

/*
savedInstanceState is only null during a fresh, cold boot. If it is not null, the phone
was simply rotated, and this block skips running to prevent active views from reset or crashing
 */
        // savedInstanceState is null only when the app fresh-boots, not on rotation
        if(savedInstanceState == null){
            /*
            spins up a secure local data stream (UserSession) inside private disk memory. If extracts
            the persistent binary login token tracking value (isLoggedIn). If the key does not exist yet
            on the device disk, it defaults to false.
             */
            SharedPreferences sharedPref = getSharedPreferences("UserSession", Context.MODE_PRIVATE);
            boolean isLoggedIn = sharedPref.getBoolean("isLoggedIn", false);

            /*
            The session restored the route. If isLoggedIn evaluates to true, the fragment transaction processor
            immediately skips the login screen, takes the dynamic fragment container window box(R.id.fragment_container),
            and mounts the active InventoryListFragment dashboard.
             */
            if(isLoggedIn){
                // If logged in, go straight to the inventory list dashboard view
                getSupportFragmentManager().beginTransaction()
                        .replace(R.id.fragment_container, new InventoryListFragment())
                        .commit();
            }
            /*
            Default security route. If the token evaluates to false, the system transaction engine instantly mounts
            Secure LoginFragment onboarding screen to block unauthorized system entry.
             */
            else {
                //If NOT logged in, route to the LoginFragment to show your inputs and buttons!
                getSupportFragmentManager().beginTransaction()
                        .replace(R.id.fragment_container, new LoginFragment())
                        .commit();
            }
        }
    }
}
