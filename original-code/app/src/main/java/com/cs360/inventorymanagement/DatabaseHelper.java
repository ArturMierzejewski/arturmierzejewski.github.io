/*
package namespace definition coupled with structural database utility models and
the Java native MessageDigest cryptography tool.
 */
package com.cs360.inventorymanagement;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
/*
Inherits the system engine behavior from SQLite OpenHelper to run this Java class into an
active structural database creator and table manager.
 */
public class DatabaseHelper extends SQLiteOpenHelper{
    /*global database configurations
    Immutable file strings defining database title on the device storage partition and
    its structural milestone release point configuration index 1
     */
    public static final String DATABASE_NAME = "InventoryManagement.db";
    public static final int DATABASE_VERSION = 1;

    //table 1; inventory table constants
    /*
    Constant description that clearly labels the table maps and physical row headers for both inventory
    rows and secure profile logs.
     */
    public static final String TABLE_INVENTORY="inventory";
    public static final String COL_ITEM_ID="id";
    public static final String COL_ITEM_NAME="name";
    public static final String COL_ITEM_QTY="quantity";

    //table 2 ; secure users table constants
    public static final String TABLE_USERS = "users";
    public static final String COL_USER_NAME = "username";
    public static final String COL_USER_PASS = "password";
    //constructor
    /*
    It explicitly requests a device context runtime permission token (Context context) and feeds
    it up to the parent engine along with permission to connect with the physical disk storage space.
     */
    public DatabaseHelper(Context context){
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    //creates the database structural tables upon fresh deployment
    /*
    override onCreate to run raw SQL script string matrices. This creates inventory management array
    table, giving each product row a self-incrementing uniques tracker numerical key.
     */
    @Override
    public void onCreate(SQLiteDatabase db) {
        // Build Inventory Table
        String createInventoryTable = "CREATE TABLE " + TABLE_INVENTORY + " (" +
                COL_ITEM_ID + " INTEGER PRIMARY KEY, " +
                COL_ITEM_NAME + " TEXT, " +
                COL_ITEM_QTY + " INTEGER)";
        db.execSQL(createInventoryTable);

        //build secure user authentication table
        /*
        builds authentication storage table block. It sets the employee username text string as the
        primary key constraint to guarantee that duplicate identities cannot be created.
         */
        String createUserTable = "CREATE TABLE " + TABLE_USERS + "(" + COL_USER_NAME + " TEXT PRIMARY KEY," +
                COL_USER_PASS + " TEXT)";
        db.execSQL(createUserTable);
    }

    //handles safe upgrades if database variables or version parameters shift
    /*
    Structural upgrade intercept loops. If tracking index numbers bump upward later, this
    drops old structures and safely rebuilds tables cleanly.
     */
    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_INVENTORY);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_USERS);
        onCreate(db);
    }

    //cryptographic
    //hashes cleartext credentials to safeguard database access from data theft
    /*
    built-in cryptographic security engine. It featches a raw SHA-256 instance pattern map via MessageDigest
    and translate the plain, cleartext user password string int a raw array of secure bytes.
     */
    private String hashPassword(String password) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(password.getBytes());
            /*
            Loops through every transformed byte item in the array, padding single digits with zero, and
            translates them into a single 64-character hexadecimal security hash string.
             */
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
            /*
            Exception handling feedback. If a platform mismatch happens with the hashing engine, it
            catches the error and cleanly passes the raw parameter along to keep the app from crashing.
             */
        } catch (NoSuchAlgorithmException e) {
            e.printStackTrace();
            return password; // System fallback
        }
    }
    //verifies whether a username is already claimed during validation checks
    /*
    Opens a read-only pipeline to query the database. It runs an isolated SQL argument line using a
    safe-binding text array to prevent SQL injection attacks. It returns true if the username is already taken.
     */
    public boolean checkUserExists(String username) {
        SQLiteDatabase db = this.getReadableDatabase();
        boolean exists = false;
        try(Cursor cursor = db.rawQuery("SELECT 1 FROM " + TABLE_USERS + " WHERE " + COL_USER_NAME + " = ?",
                new String[]{username})) {
            exists = cursor.getCount()>0;
        }
        return exists;
    }
    // Inserts a new profile, hashing the cleartext password using SHA-256
    /*
    Opens a write-enabled data pipeline. It packages incoming parameters into an asset container map(ContentValues),
    automatically passes the cleartext password through SHA-256 hashing utility, and securely writes the
    safe user account to disk.
     */
    public boolean insertUser(String username, String password) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues contentValues = new ContentValues();
        contentValues.put(COL_USER_NAME, username);
        contentValues.put(COL_USER_PASS, hashPassword(password)); // Cryptographic Hashing applied
        long result = db.insert(TABLE_USERS, null, contentValues);
        return result != -1;
    }

    // Confirms credentials by hashing input text and comparing against saved profiles
    /*
    Secure authentication verification step. It hashes the incoming login password string and checks
    if it matches the pre-computed hash saved inside SQLite. If a matching row is found, it grants the user entry.
     */
    public boolean checkUserCredentials(String username, String password) {
        SQLiteDatabase db = this.getReadableDatabase();
        boolean match = false;
        try (Cursor cursor = db.rawQuery("SELECT 1 FROM " + TABLE_USERS + " WHERE " +
                        COL_USER_NAME + " = ? AND " + COL_USER_PASS + " = ?",
                new String[]{username, hashPassword(password)})){
        match = cursor.getCount() > 0;
    }
        return match;
    }

    // =========================================================================
    //INVENTORY TRACKING DATA OPERATIONS
    // Returns all rows within the active inventory ledger to display to fragments/*
    /*
    Data extraction utility query. It runs a broad fetch and hands a scrollable data matrix object pointer
    (Cursor) back to inventory fragment list grid screen.
     */
    public Cursor getAllData() {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.rawQuery("SELECT * FROM " + TABLE_INVENTORY, null);
    }

    // Adds a tracking element to the inventory stack
    /*
    Appends a fresh product tracking line to the inventory table rows array. It returns true if the database
    insertion executes cleanly.
     */
    public boolean insertInventoryItem(String name, int quantity) {
        SQLiteDatabase db = this.getWritableDatabase();
        //find the lowest unsued Id gap before writing to disk
        int safeId = getNextAvailableItemId();
        ContentValues contentValues = new ContentValues();

        contentValues.put(COL_ITEM_ID, safeId); //explicitly insert into the gap row slot
        contentValues.put(COL_ITEM_NAME, name);
        contentValues.put(COL_ITEM_QTY, quantity);

        long result = db.insert(TABLE_INVENTORY, null, contentValues);
        return result != -1;
    }

    // Updates structural values or quantities for an existing stock element
    /*
    Direct asset updates. It targets an explicit product database item key, updates its stock quantities,
    and signals to the view layers whether the adjustment was successful.
     */
    public boolean updateInventoryItem(int id, String name, int quantity) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues contentValues = new ContentValues();
        contentValues.put(COL_ITEM_NAME, name);
        contentValues.put(COL_ITEM_QTY, quantity);
        int rowsAffected = db.update(TABLE_INVENTORY, contentValues, COL_ITEM_ID + " = ?", new String[]{String.valueOf(id)});
        return rowsAffected > 0;
    }

    // Removes an active inventory tracking tracker asset
    public boolean deleteInventoryItem(int id) {
        SQLiteDatabase db = this.getWritableDatabase();
        int rowsDeleted = db.delete(TABLE_INVENTORY, COL_ITEM_ID + " = ?", new String[]{String.valueOf(id)});
        return rowsDeleted > 0;
    }

    //Employee roster identify check
    /*
    Employee identity verification layer. It holds an array of preapproved company ID numbers. It loops
    through this roster to verify if the registering user is a real employee. If yes, it returns true, if
    not it triggers an access-denied error.
     */
    public boolean isValidCompanyEmployee(String inputId){
        //pre-approved array list of verified workforce employee ID's
        String[] approvedRoster = {"1001", "2002", "3003", "4004", "5555"};
        //scan the system array list to find an exact structural match
        for(String validId : approvedRoster){
            if(validId.equals(inputId)){
                return true;//find match the user is a real employee
            }
        }
        return false;//no match, the user is an unauthorized outsider
    }

    //delete temporary account
    public void purgeAllUserAccounts(){
        SQLiteDatabase db = this.getWritableDatabase();
        db.execSQL("DELETE FROM " + TABLE_USERS); //clear all users accounts
        db.execSQL("DELETE FROM " + TABLE_INVENTORY);//clears all stock inventory
    }

    /*Scans the inventory table to find the lowest unused integer ID gap.
    If items 1-8 exist and 9 was deleted it returns 9. If the list is unbroken it returns
    max(id)+1, if empty , it returns 1
     */
    public int getNextAvailableItemId() {
        SQLiteDatabase db = this.getReadableDatabase();
        int availableId = 1;//default fallback for an empty table
        //Loop forward indefinitely until discover an empty slot row to write to
        while (true) {
            String query = "SELECT 1 FROM " + TABLE_INVENTORY + " WHERE " + COL_ITEM_ID + " = ?";
            try (Cursor cursor = db.rawQuery(query, new String[]{String.valueOf(availableId)})) {
                //if the counts is 0, ir means this availableId is complete open and free to use
                if (cursor.getCount() == 0) {
                    return availableId;
                }
            }
            availableId++;
        }
    }
}

