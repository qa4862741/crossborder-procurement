from pathlib import Path

p = Path(r"C:\Users\Administrator\Documents\deepseek-harness\default-workspace\crossborder-procurement\android\app\src\main\res\layout\activity_demand_create.xml")
s = p.read_text(encoding="utf-8")
start = s.index("@string/label_product_name")
start = s.rfind("<TextView", 0, start)
end = s.index('android:id="@+id/step2"')
end = s.rfind("<LinearLayout", 0, end)

new_block = '''                    <TextView
                        android:layout_width="match_parent"
                        android:layout_height="wrap_content"
                        android:text="@string/products_section"
                        android:textColor="@color/ink"
                        android:textSize="13sp"
                        android:textStyle="bold" />

                    <TextView
                        android:layout_width="match_parent"
                        android:layout_height="wrap_content"
                        android:layout_marginTop="2dp"
                        android:text="@string/helper_products"
                        android:textAppearance="@style/Text.Caption"
                        android:textSize="10.5sp" />

                    <LinearLayout
                        android:id="@+id/productRows"
                        android:layout_width="match_parent"
                        android:layout_height="wrap_content"
                        android:orientation="vertical" />

                    <com.google.android.material.button.MaterialButton
                        android:id="@+id/addProductButton"
                        style="@style/Widget.CrossBorder.Button.Tonal"
                        android:layout_width="match_parent"
                        android:layout_height="44dp"
                        android:layout_marginTop="8dp"
                        android:insetTop="0dp"
                        android:insetBottom="0dp"
                        android:text="@string/add_another_product"
                        android:textSize="12.5sp" />

                    <TextView
                        android:layout_width="match_parent"
                        android:layout_height="wrap_content"
                        android:layout_marginTop="16dp"
                        android:text="@string/label_description"
                        android:textColor="@color/ink"
                        android:textSize="11.5sp"
                        android:textStyle="bold" />

                    <EditText
                        android:id="@+id/descriptionInput"
                        android:layout_width="match_parent"
                        android:layout_height="wrap_content"
                        android:layout_marginTop="5dp"
                        android:background="@drawable/bg_input_state"
                        android:gravity="top"
                        android:hint="@string/description"
                        android:inputType="textMultiLine|textCapSentences"
                        android:minLines="3"
                        android:minHeight="96dp"
                        android:textColor="@color/ink"
                        android:textColorHint="@color/ink_secondary"
                        android:textSize="14sp" />

                    <TextView
                        android:layout_width="match_parent"
                        android:layout_height="wrap_content"
                        android:layout_marginTop="3dp"
                        android:text="@string/helper_description"
                        android:textAppearance="@style/Text.Caption"
                        android:textSize="10.5sp" />

'''
s = s[:start] + new_block + s[end:]
p.write_text(s, encoding="utf-8", newline="\n")
print("step1 replaced")
