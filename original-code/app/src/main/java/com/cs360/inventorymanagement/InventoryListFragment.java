
package com.cs360.inventorymanagement;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.database.Cursor;
import android.os.Bundle;
import android.telephony.SmsManager;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import androidx.appcompat.widget.SearchView;

/*
Class declaration block containing variable links for input boxes, list view container, and tracking verification
tracker index value key(101) to handle hardware SMS permission requests.
 */
public class InventoryListFragment extends Fragment {
    private DatabaseHelper myDb;
    private LinearLayout inventoryContainer;
    private EditText editItemName, editItemQty;

    private SearchView searchView;//search bar tracking
    private String currentSearchQuery="";

    private static final int SMS_PERMISSION_CODE = 101;

    public InventoryListFragment(){
    }

    /*
    Inflates fragment_inventory_list.xml vertical scroller canvas structure directly onto the running device
    layout grid view.
     */
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_inventory_list, container, false);

        /*
        Programmatically links background Java objects to front-end XML layout element nodes.
         */
        myDb = new DatabaseHelper(requireContext());
        inventoryContainer = view.findViewById(R.id.inventory_container);
        editItemName = view.findViewById(R.id.edit_item_name);
        editItemQty = view.findViewById(R.id.edit_item_qty);
        Button btnLogout = view.findViewById(R.id.btn_logout);
        Button btnAddItem = view.findViewById(R.id.btn_add_item);
        searchView = view.findViewById(R.id.searchView);

        //Restore the typed text query if the user rotated their phone
        if(savedInstanceState != null){
            currentSearchQuery = savedInstanceState.getString("STATE_SEARCH_QUERY", "");
        }

        /*
        Listens to real-time keystroke allegations inside the top search field. As the operator types
        or wipes away text characters, it saves the current query string and systematically forces a screen refresh to filter matching inventory cards.
         */
        searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                searchView.clearFocus();//collapses keyboard focus when submit is pressed
                return true;
            }

            @Override
            public boolean onQueryTextChange(String newText) {
                //safety extract the query string and trim extra spaces
                if(newText !=null){
                    currentSearchQuery = newText.trim();
                }
                else{
                    currentSearchQuery="";
                }
                viewAllItems();//instantly force UI grid refresh with filter query applied
                return true;
            }
        });

        // Add Item Logic Loop
        /*
        Sets up a click listener for the Add Item button. When clicked, it extracts the input strings the
        asset name and stock quantity.
         */
        btnAddItem.setOnClickListener(v -> {
            String name = editItemName.getText().toString().trim();
            String qtyStr = editItemQty.getText().toString().trim();
/*
Validates that fields that aren't empty, parses the quantity string into a valid integer number, and pushes
the new item down into SQLite database table.
 */
            if (name.isEmpty() || qtyStr.isEmpty()) {
                Toast.makeText(getActivity(), "Please enter name and quantity", Toast.LENGTH_SHORT).show();
                return;
            }

            if(name.length() > 0){
                name = name.substring(0,1).toUpperCase() + name.substring(1);
            }

            int qty = Integer.parseInt(qtyStr);
            boolean isInserted = myDb.insertInventoryItem(name, qty);
/*
When an insertion success, it clears out input fields to prepare for the next entry, refreshes scrolling layout
list to show the new item, and immediately fires an internal check to see if the stock level demands an
SMS hardware text alert.
 */
            if (isInserted) {
                Toast.makeText(getActivity(), "Item added successfully", Toast.LENGTH_SHORT).show();
                editItemName.setText("");
                editItemQty.setText("");
                viewAllItems(); // Refresh display grid
                checkAndSendSMS(name, qty); // Check if stock drops to 0
            }
        });
/*
Handles application's logout security logic, it accesses local SharedPreferences partition block and runs a hard
command (editor.clear()). This invokes the active authentication session token, logging the user out.
 */
        btnLogout.setOnClickListener(v -> {
            SharedPreferences sharedPref = requireActivity().getSharedPreferences("UserSession", Context.MODE_PRIVATE);
            SharedPreferences.Editor editor = sharedPref.edit();
            editor.clear();
            editor.apply();
/*
Cleans up the workspace display and redirects the user interface back to secure login dashboard
onboarding screen.
 */
            getParentFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, new LoginFragment())
                    .commit();
        });
/*
Triggers a database query to load stored asset list on boot, then returns the inflated view layout to the host environment.
 */
        viewAllItems();

        //Repopulate search view text UI safely after an orientation shift completes
        if(currentSearchQuery.isEmpty()){
            searchView.setQuery(currentSearchQuery, false);
        }
        return view;
    }

    //remembers active query filter modification before orientation teardown takes place
    @Override
    public void onSaveInstanceState(@NonNull Bundle outState){
        super.onSaveInstanceState(outState);
        outState.putString("STATE_SEARCH_QUERY", currentSearchQuery);
    }

    /*
    Helper method to trigger a quick haptic feedback vibration buzz
     */
    private void triggerQuickVibration(Context context){
        if(context == null) return;

        if(Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            VibratorManager vibratorManager = (VibratorManager) context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
            if (vibratorManager != null) {
                Vibrator vibrato = vibratorManager.getDefaultVibrator();
                vibrato.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK));
            }
        }
        else {
            Vibrator vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
            if (vibrator != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O){
                    //20 milliseconds long, moderate intensity (128 out of 255)
                    vibrator.vibrate(VibrationEffect.createOneShot(20, 128));
                }
                else{
                    //legacy fallback for Android 7.1 and below
                    vibrator.vibrate(20);
                }
            }
        }
    }


    // GENERATES INTERACTIVE ROW COMPONENT MODULES DYNAMICALLY
    /*
    Dynamic layout rendering engine, it wipes dynamic layout container canvas area completely clean to prevent
    old listings from overlapping or duplicating, then extracts a fresh data matrix stream (Cursor) from database.
     */
    private void viewAllItems() {
        if(inventoryContainer == null){
            return;
        }
        inventoryContainer.removeAllViews(); // Reset layout canvas area
        /*
        Empty state handler, if database table contains zero stock items, it builds an on-the-fly informational
        TextView element box, formats its text sizing configuration using explicit scale-independent metrics,
        (TypeValue.COMPLEX_UNIT_SP), embeds it into the container area, and safely closes the database connection.
         */
        try (Cursor res = myDb.getAllData()) {
            if (res == null || res.getCount() == 0) {
                TextView noRecords = new TextView(getActivity());
                noRecords.setText(getString(R.string.no_inventory_records));
                //noRecords.setText("No inventory records found.");
                noRecords.setTextSize(16);
                inventoryContainer.addView(noRecords);
                return;
            }

            boolean foundAnyMatches = false;//track if any items match the active search filter

 /*
 Loops through every record row in the database array, extracting the product's unique internal index position
 id, string description name, and active count.
  */
            while (res.moveToNext()) {
                final int id = res.getInt(0);
                final String name = res.getString(1);
                final int qty = res.getInt(2);

                //verifies if the current database item matches the workspace query string, if a filter term is
                //active and the item name does not contain the target letters, it skips inflation for this item row
                if (!currentSearchQuery.isEmpty() && !name.toLowerCase().contains(currentSearchQuery.toLowerCase())) {
                    continue;//skip this item and check the next row
                }
                foundAnyMatches = true;//mark that at least ona matching item was discovered

                // 1. Create a parent Horizontal Row container
     /*
     Programmatically builds a custom horizontal row layout element box for each item (LinearLayout rowLayout).
     It adds structural spacing padding parameters and centers all components perfectly inside the row layout.
      */
                LinearLayout rowLayout = new LinearLayout(getActivity());
                rowLayout.setOrientation(LinearLayout.HORIZONTAL);

                //check if the device is landscape
                boolean isLandscape = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
                if(isLandscape){
                    rowLayout.setPadding(0,4,0,4);
                }
                else {
                    rowLayout.setPadding(0, 12, 0, 12);
                }
                rowLayout.setGravity(Gravity.CENTER_VERTICAL);

                //Highlight the entire row if the quantity <=2
                if(qty <=2){
                    rowLayout.setBackgroundColor(0xFFFFE0B2);//orange background color
                }
                else{
                    rowLayout.setBackgroundColor(0x00000000);//ensures normal items keep a transparent background
                }

                // 2. Create the item detail text tag
            /*
            Programmatically build a new product descriptor text box widget, sets its structural column
            expression ration balance weight properties 2f so it stretches to fit the screen canvas width neatly,
            and populates it with the item's live name and quantity values.
             */
                TextView itemText = new TextView(getActivity());
                itemText.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 2f));

                itemText.setText("#" + id + "."+getString(R.string.inventory_qty_format, name, qty));

                itemText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
                itemText.setTextColor(0xFF000000);

                // 3. Create the Increase (+) stock button modifier
            /*
            Programmatically builds increase(+) button modifier row widget on the fly. Clicking it triggers an inline
            update command that increments the item's database quantity by one, then immediately calls viewAllItems()
            to redraw the uploaded counts on the screen layout.
             */
                //define a shared spacing pixels value
                int spacingInPx = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 14, getResources().getDisplayMetrics());
                int largeSpacingInPx = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 18, getResources().getDisplayMetrics());

                TextView btnPlus = new TextView(requireContext());
                LinearLayout.LayoutParams plusParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                plusParams.setMargins(spacingInPx, 0, spacingInPx, 0);

                btnPlus.setLayoutParams(plusParams);
                btnPlus.setText("+");
                btnPlus.setTextSize(20);
                btnPlus.setTextColor(0xFF000000);
                btnPlus.setBackgroundColor(0xFF4CAF50);
                btnPlus.setPadding(45, 12, 45, 12);
                btnPlus.setGravity(Gravity.CENTER);

                btnPlus.setOnClickListener(v -> {
                    //trigger haptic feedback for increasing stock
                    triggerQuickVibration(v.getContext());
                    myDb.updateInventoryItem(id, name, qty + 1);
                    viewAllItems(); // Re-render the container graphics list
                });

                // 4. Create the Decrease (-) stock button modifier
     /*
     Programmatically build decrease(-) button modifier row widget. It uses a Math.max(0,..) safety trap constraint
     to prevent quantity values from dropping below zero. When clicked, it saves the uploaded count down into
     SQLite, refreshes UI list row elements on screen, and checks if the stock drop has triggered an alert condition.
      */
                TextView btnMinus = new TextView(requireContext());

                LinearLayout.LayoutParams minusParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                minusParams.setMargins(0, 0, largeSpacingInPx, 0);

                btnMinus.setLayoutParams(minusParams);
                btnMinus.setText("-");
                btnMinus.setTextSize(20);
                btnMinus.setTextColor(0xFF000000);
                btnMinus.setBackgroundColor(0xFFFF9800);
                btnMinus.setPadding(45, 12, 45, 12);
                btnMinus.setGravity(Gravity.CENTER);
                btnMinus.setOnClickListener(v -> {
                    //trigger haptic feedback for decreasing stock
                    triggerQuickVibration(v.getContext());
                    int newQty = Math.max(0, qty - 1);
                    myDb.updateInventoryItem(id, name, newQty);
                    viewAllItems();
                    checkAndSendSMS(name, newQty); // Check if modified quantity dropped to zero
                });

                // 5. Create the Delete Trash button modifier
    /*
    Programmatically build Delete(x) row modifier widget. It formats its layout background node using an explicit
    red hexadecimal color block. Clicking it cleanly deletes the chosen row out of the SQLite tables.
     */
                TextView btnDelete = new TextView(requireContext());
                LinearLayout.LayoutParams deleteParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                deleteParams.setMargins(0, 0, 0, 0);
                btnDelete.setLayoutParams(deleteParams);
                btnDelete.setText("X");
                btnDelete.setTextSize(20);
                btnDelete.setTextColor(0xFF000000);
                btnDelete.setMinHeight(0);
                btnDelete.setMinWidth(0);
                btnDelete.setPadding(45, 12, 45, 12);
                btnDelete.setBackgroundColor(0xFFFF3333); // Set background color to red
                btnDelete.setOnClickListener(v -> {
                    //trigger vibration feedback for delete action
                    triggerQuickVibration(v.getContext());
                    myDb.deleteInventoryItem(id);
                    viewAllItems();
                });

                // Bind individual sub-elements directly to our horizontal operational row layout
 /*
 Gathers freshly assembled sub-widget components, nests them into new horizontal row layout box, and inject
 that complete functional row straight into screen container.
  */
                rowLayout.addView(itemText);
                rowLayout.addView(btnPlus);
                rowLayout.addView(btnMinus);
                rowLayout.addView(btnDelete);

                // Push our newly fabricated functional row item straight into our scroll screen container
                inventoryContainer.addView(rowLayout);
            }
            res.close();

  /*
If the database contains records but non match the string typed inside the SearchView
this displays a dedicated fallback message indicating no matches found
 */
            if (!foundAnyMatches) {
                TextView noMatches = new TextView(getActivity());
                noMatches.setText(getString(R.string.no_search_matches_found));
                //noMatches.setText("No products match your search query.");
                noMatches.setTextSize(16);
                noMatches.setPadding(0, 12, 0, 0);
                inventoryContainer.addView(noMatches);
            }
        }
    }


    // =========================================================================
    // SMS MANAGEMENT ALERTS METHOD BLOCKS
    // =========================================================================
/*
Low stock depletion handler, if an entry field update from a stock level to exactly 0, it catches the change
immediately and fires a bright visual alert Toast notification onto the screen interface.
 */
    private void checkAndSendSMS(String itemName, int quantity) {

        if (quantity == 0) {
            Toast.makeText(getActivity()," Critical Alert: '"+itemName+"' is completely OUT OF STOCK", Toast.LENGTH_LONG).show();

/*
Handles runtime permission controls, it queries the phone's native security level. If the user has already
approved messaging permissions, it triggers background text alert routine, if not, it requests the native
system permission dialog box overlay.
 */
            if (getContext() != null && ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED) {
                sendLowStockSMS(itemName);
            } else {
                requestPermissions(new String[]{Manifest.permission.SEND_SMS}, SMS_PERMISSION_CODE);
            }
        }
    }

    private void sendLowStockSMS(String itemName) {
        try {
            String phoneNumber = "5556667777";
            String message = "ALERT: StockTrack item '" + itemName + "' has hit ZERO inventory stock!";

            SmsManager smsManager;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                smsManager = requireContext().getSystemService(SmsManager.class); // API 31+
            } else {
                smsManager = SmsManager.getDefault(); // Legacy Fallback
            }

            if (smsManager != null) {
                smsManager.sendTextMessage(phoneNumber, null, message, null, null);
                Toast.makeText(getContext(), "Low stock alert SMS generated and transmitted.", Toast.LENGTH_SHORT).show();
            }

        }
        catch (Exception e) {
            if(getContext() != null) {
                Toast.makeText(requireContext(), getString(R.string.sms_failed_to_deploy), Toast.LENGTH_SHORT).show();
            }
            Log.e("InventorySMS", "automated low stock notification failed to dispatch", e);
        }
    }

    /*
    Override fragment native callback to catch and process SMS request upon user permission response.
    It prevents the app from dropping the prompt status result if the user  rotates the device mid-selection.
     */
    @SuppressWarnings("deprecation")
    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permission, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permission, grantResults);
        if (requestCode == SMS_PERMISSION_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(getContext(), "SMS Permission Granted! Out of stock are now active.", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(getContext(), "SMS Permission Denied. System text notification disabled.", Toast.LENGTH_LONG).show();
            }
        }
    }
}

