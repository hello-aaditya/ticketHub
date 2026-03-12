/**
 * Logout Confirmation Overlay
 * ---------------------------
 * Intercepts every <form> whose action ends with /logout.
 * Shows a fixed-position dark overlay with "Are you sure?" + Yes/No.
 * Works regardless of Bootstrap navbar collapse state.
 */
(function () {
    'use strict';

    var overlay = document.createElement('div');
    overlay.id = 'logoutOverlay';
    overlay.innerHTML =
        '<div id="logoutBox">' +
        '  <p style="margin:0 0 1rem;font-size:1.1rem;font-weight:600;color:#f0f0f0;"><i class="bi bi-box-arrow-right" style="color:#ff6a00;margin-right:8px;"></i>Are you sure you want to logout?</p>' +
        '  <button id="logoutYes" style="background-color:#ff6a00;color:#000;border:none;border-radius:6px;font-weight:600;padding:0.4rem 1rem;min-width:100px;cursor:pointer;">Yes, logout</button>' +
        '  <button id="logoutNo"  style="background-color:transparent;color:#ff6a00;border:1px solid #ff6a00;border-radius:6px;font-weight:600;padding:0.4rem 1rem;min-width:80px;margin-left:0.5rem;cursor:pointer;">Cancel</button>' +
        '</div>';

    // Inline styles for overlay (no external CSS dependency)
    overlay.style.cssText =
        'display:none;position:fixed;top:0;left:0;width:100%;height:100%;' +
        'background:rgba(0,0,0,.65);z-index:99999;' +
        'justify-content:center;align-items:center;';

    var box = overlay.querySelector('#logoutBox');
    box.style.cssText =
        'background:#1a1a1a;border:1px solid #ff6a00;border-radius:10px;' +
        'padding:1.5rem 2rem;text-align:center;box-shadow:0 8px 32px rgba(255,106,0,0.15);';

    document.addEventListener('DOMContentLoaded', function () {
        document.body.appendChild(overlay);

        var pendingForm = null;

        // Intercept every logout form submission
        document.querySelectorAll('form').forEach(function (form) {
            var action = form.getAttribute('action') || form.action || '';
            if (action.indexOf('/logout') === -1) return;

            form.addEventListener('submit', function (e) {
                e.preventDefault();
                pendingForm = form;
                overlay.style.display = 'flex';
            });
        });

        // Yes → submit the original form
        document.getElementById('logoutYes').addEventListener('click', function () {
            if (pendingForm) {
                // Bypass our listener: create a hidden clone and submit
                var clone = pendingForm.cloneNode(true);
                clone.style.display = 'none';
                document.body.appendChild(clone);
                clone.submit();
            }
        });

        // No → close overlay
        document.getElementById('logoutNo').addEventListener('click', function () {
            overlay.style.display = 'none';
            pendingForm = null;
        });

        // Click outside the box → close
        overlay.addEventListener('click', function (e) {
            if (e.target === overlay) {
                overlay.style.display = 'none';
                pendingForm = null;
            }
        });
    });
})();
