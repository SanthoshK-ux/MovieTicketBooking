/* SmartMovieBooking food cart.
   Maintains the customer cart in localStorage, renders it beside the menu,
   and serialises the order as "foodItemId:quantity;foodItemId:quantity". */

(function () {
    const CART_KEY = 'smb-food-cart';
    const cartList = document.getElementById('cartList');
    const cartTotal = document.getElementById('cartTotal');
    const orderSpecInput = document.getElementById('orderSpecInput');

    function readCart() {
        try {
            return JSON.parse(localStorage.getItem(CART_KEY)) || {};
        } catch (e) {
            return {};
        }
    }

    function writeCart(cart) {
        localStorage.setItem(CART_KEY, JSON.stringify(cart));
    }

    function render() {
        const cart = readCart();
        const keys = Object.keys(cart);
        if (!keys.length) {
            cartList.textContent = 'Your cart is empty.';
            cartTotal.textContent = '₹0';
            return;
        }
        cartList.innerHTML = keys.map(id => {
            const item = cart[id];
            return '<div class="d-flex justify-content-between py-1 border-bottom">'
                    + '<span>' + item.name + ' × ' + item.qty + '</span>'
                    + '<span>₹' + (item.price * item.qty).toFixed(2)
                    + ' <button class="btn btn-sm btn-outline-danger py-0 px-1" data-remove="' + id + '">×</button></span>'
                    + '</div>';
        }).join('');
        const total = keys.reduce((sum, id) => sum + cart[id].price * cart[id].qty, 0);
        cartTotal.textContent = '₹' + total.toFixed(2);
        cartList.querySelectorAll('[data-remove]').forEach(btn => {
            btn.addEventListener('click', () => {
                const cart2 = readCart();
                delete cart2[btn.dataset.remove];
                writeCart(cart2);
                render();
            });
        });
    }

    document.querySelectorAll('.food-add').forEach(button => {
        button.addEventListener('click', () => {
            const cart = readCart();
            const id = button.dataset.id;
            if (cart[id]) {
                cart[id].qty += 1;
            } else {
                cart[id] = {
                    name: button.dataset.name,
                    price: parseFloat(button.dataset.price),
                    qty: 1
                };
            }
            writeCart(cart);
            render();
        });
    });

    window.validateCart = function () {
        const cart = readCart();
        const keys = Object.keys(cart);
        if (!keys.length) {
            alert('Your cart is empty. Add at least one item.');
            return false;
        }
        orderSpecInput.value = keys.map(id => id + ':' + cart[id].qty).join(';');
        writeCart({});
        return true;
    };

    render();
})();
