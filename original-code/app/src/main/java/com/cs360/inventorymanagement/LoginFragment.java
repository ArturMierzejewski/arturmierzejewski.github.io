
package com.cs360.inventorymanagement;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

/*
Inherits from the base Fragment wrapper model and sets up local private placeholder parameter for input
boxes, entry keys, and actio triggers.
 */
public class LoginFragment extends Fragment {
    private DatabaseHelper myDb;
    private EditText editUsername, editPassword, editEmployeeId;
    private Button btnLogin, btnRegister, btnBackToLogin;
    //create a tracker state true if showing registration field, false if showing logging field
    private boolean isRegisterMode = false;

    public LoginFragment(){
    }

    /*
    Inflates fragment_login.xml layout tree into a readable Java memory stream object view (View view),
    establishing responsive input structure panel on the active screen canvas.
     */
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        // 1. Inflate the correct login XML template
        View view = inflater.inflate(R.layout.fragment_login, container, false);

        // 2. Link native systems and XML component IDs
        /*
        Users requireContext() to give database access to the host window's system permission. It then links
         Java variables to XML component IDs (findById) and fires up the action listeners.
         */
        myDb = new DatabaseHelper(requireContext());
        editUsername = view.findViewById(R.id.edit_username);
        editEmployeeId = view.findViewById(R.id.edit_employee_id);
        editPassword = view.findViewById(R.id.edit_password);
        btnLogin = view.findViewById(R.id.btn_login);
        btnRegister = view.findViewById(R.id.btn_register);
        btnBackToLogin = view.findViewById(R.id.btn_back_to_login);

        //restore the UI state if the phone was rotated mid-entry
        if (savedInstanceState != null) {
            isRegisterMode = savedInstanceState.getBoolean("STATE_REGISTER_MODE", false);
        }
        updateUiLayoutState();
        setupAuthActions();
        return view;
    }

    //Saves the UI state right before the system triggers a screen orientation rotation
    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean("STATE_REGISTER_MODE", isRegisterMode);
    }

    /*
    Attaches an active execution click listener onto the standard SignIn button. When clicked, it extracts the
    input strings and trims away accidental blank spacing padding.
     */
    private void setupAuthActions() {
        // Sign In Handle Logic Block, only username and password
        btnLogin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                //prevent database context crashes on device rotation
                if(myDb == null && getContext() != null){
                    myDb = new DatabaseHelper(getContext().getApplicationContext());
                }
                if(myDb == null){
                    Toast.makeText(getActivity(),"System Error: Database connection failed.", Toast.LENGTH_SHORT).show();
                    return;
                }

                String user = editUsername.getText().toString().trim();
                String pass = editPassword.getText().toString().trim();
/*
Enforces a quick fallback validation intercept. If a user tries to submit an empty form, it stops execution
and drops an immediate visual Toast instruction notification.
 */
                if (user.isEmpty() || pass.isEmpty()) {
                    Toast.makeText(getActivity(), "Please enter all credentials", Toast.LENGTH_SHORT).show();
                    return;
                }
    /*
    Automatically capitalizes the first character of the username.
    This ensures registration and credential lookups match seamlessly without case-sensitive errors
     */
                if(user.length() > 0){
                    user = user.substring(0,1).toUpperCase() + user.substring(1);
                }

                if (isRegisterMode) {
                    //account creation with validation constraints
                    String emplId = editEmployeeId.getText().toString().trim();

                    if (emplId.isEmpty()) {
                        Toast.makeText(getActivity(), "Please fill out of all fields", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    //validate 4 digits employee number
                    /*
                Enforces a structural format check. If the employee code pattern entry is not exactly 4 digits
                long, it halts the loop and highlights the error visually inside the input field.
                 */
                    if (emplId.length() != 4) {
                        editEmployeeId.setError("Employee ID must be exactly 4 digits.");
                        return;
                    }

                    //strict company identity check verification
                    /*
                Enforces Strict Identity Validation Check, it sends the entered id up to database helper to verify
                it against the company's pre-approved workforce roster. If the code is invalid or unknown, it blocks
                the signup attempt immediately.
                 */
                    if (!myDb.isValidCompanyEmployee(emplId)) {
                        editEmployeeId.setError("Unauthorized Code: Not a registered Company Employee.");
                        Toast.makeText(getActivity(), "Access Denied: Invalid Employee Identity", Toast.LENGTH_LONG).show();
                        return;
                    }
                    //check entry lengths
                /*
                Mandates robust account criteria matching all requirements as username>=4 characters, password>=6 and
                include at least one numerical digit.
                 */
                    if (user.length() < 4) {
                        editUsername.setError("Username must be at least 4 characters.");
                        return;
                    }
                    if (pass.length() < 6) {
                        editPassword.setError("Password must be at least 6 characters.");
                        return;
                    }
                    if (!pass.matches(".*\\d.*")) {
                        editPassword.setError("Password must contain at least one number.");
                        return;
                    }

                    //if secure constrains clear, run duplicate check inside local SQLite system
                /*
                Checks if the username is already taken. If it is clean and unique, it passes the data
                down to the local SQLite database to create the new account securely.
                 */
                    if (myDb.checkUserExists(user)) {
                        Toast.makeText(getActivity(), "User already exists! Try logging in.", Toast.LENGTH_LONG).show();
                    } else {
                        boolean inserted = myDb.insertUser(user, pass);
                        if (inserted) {
                            Toast.makeText(getActivity(), "Account created successfully!", Toast.LENGTH_SHORT).show();
                            //clear entries and toggle interface layout parameters back to standard log view mode
                        /*
                        Wipes the input text boxes after a successful registration and rests the form layout elements
                        cleanly back  to standard login mode (hiding the employee id field and making the sign-in button visible again).
                         */
                            editEmployeeId.setText("");
                            editUsername.setText("");
                            editPassword.setText("");

                            isRegisterMode = false;
                            updateUiLayoutState();
                        }
                    }
                } else {
                    //standard sign in logic block
/*
Runs cryptographic query parameters. If authentication clears successful, it accesses local device cache
storage space, generates a Persistent Login Session Token, and saves the worker's name to the disk.
 */
                    if (myDb.checkUserCredentials(user, pass)) {
                        // Cache session status in local device memory disk volumes
                        SharedPreferences sharedPref = requireActivity().getSharedPreferences("UserSession", Context.MODE_PRIVATE);
                        SharedPreferences.Editor editor = sharedPref.edit();
                        editor.putBoolean("isLoggedIn", true);
                        editor.putString("username", user);
                        editor.apply();

                    /*
                    Provides user feedback. If access is approved the employee directly over to the main
                    stock manager view; if credentials fail, it shows an access-denied notification.
                     */
                        Toast.makeText(getActivity(), "Login Successful", Toast.LENGTH_SHORT).show();
                        navigateToInventory();
                    } else {
                        Toast.makeText(getActivity(), "Invalid Username or Password", Toast.LENGTH_SHORT).show();
                    }
                }
            }
        });

        //account creation UI toggle click listener
        btnRegister.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                isRegisterMode = true;
                updateUiLayoutState();
            }
        });

        //back to log in click listener so users can escape registration mode if they choose to
        btnBackToLogin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                isRegisterMode = false;
                updateUiLayoutState();
            }
        });
    }
//decoupled UI updates so they run safely on initial boots and instantly following rotations
    private void updateUiLayoutState(){
        if(isRegisterMode){
            editEmployeeId.setVisibility(View.VISIBLE);
            btnBackToLogin.setVisibility(View.VISIBLE);
            btnLogin.setText("Register Now");
            btnRegister.setVisibility(View.GONE);
        }
        else{
            editEmployeeId.setVisibility(View.GONE);
            btnBackToLogin.setVisibility(View.GONE);
            btnLogin.setText("Sign In");
            btnRegister.setVisibility(View.VISIBLE);
        }
    }
 /*
 Screen swapping helper method. It uses the host activity's fragment manager to load up
interactive inventory list layout framework cleanly.
  */
    private void navigateToInventory(){
        getParentFragmentManager().beginTransaction().replace(R.id.fragment_container, new InventoryListFragment()).commit();
    }
}


