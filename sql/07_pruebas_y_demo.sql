SET SERVEROUTPUT ON
DECLARE
  v_id NUMBER;
  v_total NUMBER;
  v_skus pkg_gestion_nodo.t_varray_skus;
BEGIN
  pkg_gestion_nodo.sp_procesar_venta(1, 1, 1, v_id, v_total);
  pkg_gestion_nodo.sp_procesar_venta(2, 6, 3, v_id, v_total);
  pkg_gestion_nodo.sp_procesar_venta(pkg_gestion_nodo.fn_buscar_cliente_rut('33333333-3').id_cliente, 8, 2, v_id, v_total);
  sp_actualizar_stock_producto(2, 5);
  COMMIT;
  sp_generar_reporte_critico;
  v_skus := pkg_gestion_nodo.fn_skus_criticos;
  DBMS_OUTPUT.PUT_LINE('SKU críticos: ' || v_skus.COUNT);
  BEGIN
    pkg_gestion_nodo.sp_procesar_venta(1, 3, 999, v_id, v_total);
  EXCEPTION WHEN pkg_gestion_nodo.e_stock_insuficiente THEN DBMS_OUTPUT.PUT_LINE(SQLERRM);
  END;
END;
/
CALL sp_generar_reporte_critico();
CALL pkg_gestion_nodo.sp_reporte_criticos();
CALL sp_reponer_criticos_categoria(3, 10);
COMMIT;
SELECT fn_valorizacion_inventario AS valor_neto FROM dual;
SELECT pedi.id_pedido, pedi.total_pedido, fn_calcular_total_pedido(pedi.id_pedido) AS total_funcion FROM pedido pedi;
SELECT * FROM auditoria_movimientos ORDER BY id_auditoria;
