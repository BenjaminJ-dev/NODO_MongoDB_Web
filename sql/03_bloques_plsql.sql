SET SERVEROUTPUT ON
-- 1. RECORD + VARRAY con BULK COLLECT
DECLARE
  TYPE t_rec_producto_critico IS RECORD (
    sku producto.sku%TYPE, nombre producto.nombre%TYPE,
    stock_actual producto.stock_actual%TYPE, stock_minimo producto.stock_minimo%TYPE);
  TYPE t_varray_criticos IS VARRAY(50) OF t_rec_producto_critico;
  v_criticos t_varray_criticos;
  CURSOR c_criticos IS
    SELECT sku, nombre, stock_actual, stock_minimo FROM producto
    WHERE stock_actual < stock_minimo ORDER BY sku;
BEGIN
  OPEN c_criticos;
  FETCH c_criticos BULK COLLECT INTO v_criticos LIMIT 50;
  CLOSE c_criticos;
  FOR i IN 1 .. v_criticos.COUNT LOOP
    DBMS_OUTPUT.PUT_LINE(v_criticos(i).sku || ' ' || v_criticos(i).nombre || ': ' ||
      v_criticos(i).stock_actual || '/' || v_criticos(i).stock_minimo);
  END LOOP;
END;
/
-- 2. Cursores sin y con parámetro en loops anidados
DECLARE
  CURSOR c_categoria IS SELECT id_categoria, nombre FROM categoria ORDER BY id_categoria;
  CURSOR c_producto (p_id_categoria NUMBER) IS
    SELECT prod.nombre, prod.stock_actual, prod.precio_unitario, prov.nombre AS proveedor
    FROM producto prod JOIN proveedor prov ON prov.id_proveedor = prod.id_proveedor
    WHERE prod.id_categoria = p_id_categoria ORDER BY prod.nombre;
  v_categ c_categoria%ROWTYPE;
  v_prod c_producto%ROWTYPE;
  v_stock NUMBER;
  v_valor NUMBER;
BEGIN
  OPEN c_categoria;
  LOOP
    FETCH c_categoria INTO v_categ;
    EXIT WHEN c_categoria%NOTFOUND;
    v_stock := 0;
    v_valor := 0;
    OPEN c_producto(v_categ.id_categoria);
    LOOP
      FETCH c_producto INTO v_prod;
      EXIT WHEN c_producto%NOTFOUND;
      DBMS_OUTPUT.PUT_LINE('   ' || v_prod.nombre || ' (' || v_prod.proveedor || '): ' || v_prod.stock_actual);
      v_stock := v_stock + v_prod.stock_actual;
      v_valor := v_valor + v_prod.stock_actual * v_prod.precio_unitario;
    END LOOP;
    CLOSE c_producto;
    DBMS_OUTPUT.PUT_LINE(v_categ.nombre || ': ' || v_stock || ' unidades, $' || v_valor);
  END LOOP;
  CLOSE c_categoria;
END;
/
-- 3. Excepciones predefinidas y de usuario
DECLARE
  e_stock_insuficiente EXCEPTION;
  PRAGMA EXCEPTION_INIT(e_stock_insuficiente, -20001);
  v_nombre producto.nombre%TYPE;
  v_num NUMBER;
BEGIN
  BEGIN
    SELECT nombre INTO v_nombre FROM producto WHERE id_producto = 999;
  EXCEPTION WHEN NO_DATA_FOUND THEN DBMS_OUTPUT.PUT_LINE('NO_DATA_FOUND: producto 999');
  END;
  BEGIN
    SELECT nombre INTO v_nombre FROM producto WHERE id_categoria = 1;
  EXCEPTION WHEN TOO_MANY_ROWS THEN DBMS_OUTPUT.PUT_LINE('TOO_MANY_ROWS: categoría 1');
  END;
  BEGIN
    v_num := 1 / 0;
  EXCEPTION WHEN ZERO_DIVIDE THEN DBMS_OUTPUT.PUT_LINE('ZERO_DIVIDE controlado');
  END;
  BEGIN
    SELECT stock_actual INTO v_num FROM producto WHERE id_producto = 3;
    IF v_num < 100 THEN
      RAISE_APPLICATION_ERROR(-20001, 'Stock insuficiente');
    END IF;
  EXCEPTION WHEN e_stock_insuficiente THEN DBMS_OUTPUT.PUT_LINE(SQLERRM);
  END;
END;
/
