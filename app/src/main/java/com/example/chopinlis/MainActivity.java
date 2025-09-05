package com.example.chopinlis;

import android.app.DatePickerDialog;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.chopinlis.adapters.ProductAdapter;
import com.example.chopinlis.database.DatabaseHelper;
import com.example.chopinlis.models.Product;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {
    private static final String TAG = "MainActivity";
    private DatabaseHelper dbHelper;
    private ProductAdapter adapter;
    private String currentFilter = "todos";
    private String currentDate = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        try {
            EdgeToEdge.enable(this);
            setContentView(R.layout.activity_main);

            // Inicializar base de datos
            dbHelper = new DatabaseHelper(this);

            // Asegurarse de que la base de datos existe y está accesible
            SQLiteDatabase db = dbHelper.getWritableDatabase();
            if (db != null && db.isOpen()) {
                db.close();
            }

            setupUI();

        } catch (Exception e) {
            Log.e(TAG, "Error en onCreate", e);
            Toast.makeText(this, "Error al iniciar la aplicación", Toast.LENGTH_LONG).show();
        }
    }

    private void setupUI() {
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // Configurar Toolbar
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        // Configurar RecyclerView
        RecyclerView recyclerView = findViewById(R.id.recyclerView);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ProductAdapter();
        recyclerView.setAdapter(adapter);

        // Configurar FAB
        FloatingActionButton fab = findViewById(R.id.fab);
        fab.setOnClickListener(v -> showAddProductDialog());

        // Configurar listener para cambios en productos
        adapter.setOnProductClickListener(new ProductAdapter.OnProductClickListener() {
            @Override
            public void onStatusChanged(Product product, boolean isChecked) {
                updateProductStatus(product, isChecked);
            }

            @Override
            public void onProductClick(Product product) {
                showEditProductDialog(product);
            }
        });

        // Cargar productos
        loadProducts();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_main, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.action_filter) {
            showFilterDialog();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void showAddProductDialog() {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_add_product, null);
        EditText nameInput = dialogView.findViewById(R.id.productNameInput);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.add_product)
                .setView(dialogView)
                .setPositiveButton(R.string.action_save, (dialog, which) -> {
                    String name = nameInput.getText().toString();
                    if (!name.isEmpty()) {
                        addProduct(name);
                    }
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void addProduct(String name) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(DatabaseHelper.COLUMN_NAME, name);
        values.put(DatabaseHelper.COLUMN_STATUS, "Pendiente");
        values.put(DatabaseHelper.COLUMN_DATE, getCurrentDate());

        db.insert(DatabaseHelper.TABLE_PRODUCTS, null, values);
        loadProducts();
    }

    private void loadProducts() {
        List<Product> products = new ArrayList<>();
        SQLiteDatabase db = null;
        Cursor cursor = null;

        try {
            db = dbHelper.getReadableDatabase();

            if (db == null || !db.isOpen()) {
                Toast.makeText(this, "Error al acceder a la base de datos", Toast.LENGTH_LONG).show();
                return;
            }

            String selection = null;
            String[] selectionArgs = null;

            if (!"todos".equals(currentFilter)) {
                selection = DatabaseHelper.COLUMN_STATUS + " = ?";
                selectionArgs = new String[]{currentFilter};
            }

            if (currentDate != null) {
                selection = (selection != null) ? selection + " AND " : "";
                selection += DatabaseHelper.COLUMN_DATE + " = ?";
                String[] newSelectionArgs = new String[selectionArgs == null ? 1 : selectionArgs.length + 1];
                if (selectionArgs != null) {
                    System.arraycopy(selectionArgs, 0, newSelectionArgs, 0, selectionArgs.length);
                }
                newSelectionArgs[newSelectionArgs.length - 1] = currentDate;
                selectionArgs = newSelectionArgs;
            }

            cursor = db.query(
                    DatabaseHelper.TABLE_PRODUCTS,
                    null,
                    selection,
                    selectionArgs,
                    null,
                    null,
                    DatabaseHelper.COLUMN_DATE + " DESC"
            );

            if (cursor != null && cursor.moveToFirst()) {
                do {
                    try {
                        long id = cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_ID));
                        String name = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_NAME));
                        String status = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_STATUS));
                        String date = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_DATE));
                        products.add(new Product(id, name, status, date));
                    } catch (Exception e) {
                        Log.e(TAG, "Error al leer producto de la base de datos", e);
                    }
                } while (cursor.moveToNext());
            }
        } catch (Exception e) {
            Log.e(TAG, "Error al cargar productos", e);
            runOnUiThread(() -> {
                Toast.makeText(this, "Error al cargar los productos", Toast.LENGTH_LONG).show();
            });
        } finally {
            if (cursor != null) {
                cursor.close();
            }
            if (db != null && db.isOpen()) {
                db.close();
            }
        }

        if (adapter != null) {
            adapter.setProducts(products);
        }
    }

    private void updateProductStatus(Product product, boolean isChecked) {
        if (product == null) return;

        SQLiteDatabase db = null;
        try {
            db = dbHelper.getWritableDatabase();
            ContentValues values = new ContentValues();
            values.put(DatabaseHelper.COLUMN_STATUS, isChecked ? "Comprado" : "Pendiente");

            int rows = db.update(
                    DatabaseHelper.TABLE_PRODUCTS,
                    values,
                    DatabaseHelper.COLUMN_ID + " = ?",
                    new String[]{String.valueOf(product.getId())}
            );

            if (rows > 0) {
                loadProducts();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error al actualizar el estado del producto", e);
            Toast.makeText(this, "Error al actualizar el estado", Toast.LENGTH_SHORT).show();
        } finally {
            if (db != null && db.isOpen()) {
                db.close();
            }
        }
    }

    private void showFilterDialog() {
        String[] options = {getString(R.string.all), getString(R.string.status_pending),
                getString(R.string.status_purchased), getString(R.string.filter_by_date)};

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.filter)
                .setItems(options, (dialog, which) -> {
                    if (which == 3) {
                        showDatePicker();
                    } else {
                        currentDate = null;
                        currentFilter = which == 0 ? "todos" :
                                (which == 1 ? "Pendiente" : "Comprado");
                        loadProducts();
                    }
                })
                .show();
    }

    private void showDatePicker() {
        Calendar calendar = Calendar.getInstance();
        DatePickerDialog datePickerDialog = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    calendar.set(year, month, dayOfMonth);
                    currentDate = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                            .format(calendar.getTime());
                    loadProducts();
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
        );
        datePickerDialog.show();
    }

    private void showEditProductDialog(Product product) {
        if (product == null) return;

        try {
            View dialogView = getLayoutInflater().inflate(R.layout.dialog_add_product, null);
            EditText nameInput = dialogView.findViewById(R.id.productNameInput);
            nameInput.setText(product.getName());

            new MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.edit_product)
                    .setView(dialogView)
                    .setPositiveButton(R.string.action_save, (dialog, which) -> {
                        String name = nameInput.getText().toString();
                        if (!name.isEmpty()) {
                            updateProduct(product.getId(), name);
                        }
                    })
                    .setNegativeButton(R.string.action_cancel, null)
                    .setNeutralButton(R.string.delete, (dialog, which) -> {
                        if (product != null) {
                            deleteProduct(product.getId());
                        }
                    })
                    .show();
        } catch (Exception e) {
            Log.e(TAG, "Error al mostrar diálogo de edición", e);
            Toast.makeText(this, "Error al editar el producto", Toast.LENGTH_SHORT).show();
        }
    }

    private void updateProduct(long id, String name) {
        try {
            SQLiteDatabase db = dbHelper.getWritableDatabase();
            ContentValues values = new ContentValues();
            values.put(DatabaseHelper.COLUMN_NAME, name);

            db.update(
                    DatabaseHelper.TABLE_PRODUCTS,
                    values,
                    DatabaseHelper.COLUMN_ID + " = ?",
                    new String[]{String.valueOf(id)}
            );
            loadProducts();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void deleteProduct(long id) {
        try {
            SQLiteDatabase db = dbHelper.getWritableDatabase();
            db.delete(
                    DatabaseHelper.TABLE_PRODUCTS,
                    DatabaseHelper.COLUMN_ID + " = ?",
                    new String[]{String.valueOf(id)}
            );
            loadProducts();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private String getCurrentDate() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                .format(Calendar.getInstance().getTime());
    }
}