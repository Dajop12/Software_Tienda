# Software Tienda

Punto de venta para tiendas y minimarkets: vender, cobrar, llevar el fiado, cuidar el inventario y cerrar la caja. Funciona en tu computadora, sin internet.

## Abrir la tienda

1. Instala el **JDK 17 o más nuevo** desde [adoptium.net](https://adoptium.net) (solo la primera vez).
2. Abre el programa:
   - **Windows:** doble clic en `Iniciar Tienda.bat`.
   - **Linux o Mac:** ejecuta `./iniciar.sh`.

La primera vez, tres pasos cortos te piden el nombre de la tienda, tu nombre con una contraseña, y si quieres empezar con productos de muestra o con la tienda vacía.

## Cómo se usa

| Quiero… | Dónde |
| :-- | :-- |
| Cobrar | **Vender**: toca los productos y pulsa *Cobrar*. Calcula el cambio. |
| Fiar | En *Cobrar*, elige **Fiado** y el cliente. |
| Recibir un pago de fiado | **Clientes**: toca a la persona y pulsa *Recibir pago*. |
| Anotar mercancía que llegó | **Productos**: toca el producto y pulsa *Llegó mercancía*. |
| Dar una factura | Al terminar de cobrar, o después en **Ventas**: pulsa *Factura*. Se imprime o se guarda en PDF. |
| Cancelar una venta | **Ventas**: toca la venta y cancélala. Los productos y la deuda regresan solos. |
| Cerrar el día | **Vender**: *Cerrar caja*. Cuentas el dinero y te dice si falta o sobra. |
| Recuperar una copia | **Ajustes**: *Copias de seguridad*. |

Atajos: `Ctrl+1`, `Ctrl+2`… cambian de pantalla; en Vender, `F2` busca y `F4` cobra. El lector de código de barras funciona en el buscador.

## Quién puede hacer qué

| Papel | Permisos |
| :-- | :-- |
| **Jefe** (`ADMIN`) | Todo: costos, ganancias, productos, equipo y ajustes. |
| **Vendedor** (`VENDEDOR`) | Vende, cobra, atiende el fiado y su caja. Ve los productos, sin costos ni ganancias. |
| **Solo mirar** (`CONSULTA`) | Ve productos y ventas, sin cambiar nada. |

Las cuentas nuevas las crea el jefe en **Equipo**.

## Tus datos

- Todo se guarda en la carpeta `data/`, junto al programa. Las copias van a `backup/`.
- Cada día se hace una copia automática y se conservan las últimas 14.
- Las copias están cifradas con `data/backup.key`. **Guarda ese archivo en otro lugar (una USB, por ejemplo): sin él, las copias no se pueden abrir.**
- Los datos de la versión anterior se abren sin hacer nada.

## Para desarrollar

```
src/
  App.java          arranque
  dominio/          Producto, Cliente, Venta, TurnoCaja, Pago…
  datos/            GestorDatos: guarda y aplica las reglas de la tienda
  servicio/         usuarios, copias, configuración, dinero, sincronización
  infraestructura/  API para la app del jefe (puerto 8080)
  vista/
    componentes/    tema, botones, tablas, diálogos
    dialogos/       cobrar, producto, cliente, caja, ticket
    pantallas/      una clase por pantalla
  recursos/         iconos y tipografía
pruebas/            pruebas de la lógica
android-jefe/       app del jefe para Android
api/                documentación de esa app
```

Pruebas (usan una carpeta temporal, nunca tus datos):

```bash
./pruebas/probar.sh
```

Java Swing con [FlatLaf](https://www.formdev.com/flatlaf/). Iconos [Lucide](https://lucide.dev) (ISC) y tipografía Atkinson Hyperlegible (OFL); sus licencias están en `src/recursos/`.
