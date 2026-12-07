(function () {
    const modalitySelect = document.getElementById('modality');
    const offerSelect = document.getElementById('offerId');
    if (!modalitySelect || !offerSelect) return;

    const allOptions = Array.from(offerSelect.options)
        .filter((opt) => opt.value)
        .map((opt) => ({
            value: opt.value,
            text: opt.textContent,
            modality: opt.getAttribute('data-modality')
        }));

    function filterOffers() {
        const selectedModality = modalitySelect.value;
        const currentOffer = offerSelect.value;

        offerSelect.innerHTML = '';
        const placeholder = document.createElement('option');
        placeholder.value = '';
        placeholder.textContent = selectedModality
            ? 'Selecciona un grado'
            : 'Selecciona primero una modalidad';
        offerSelect.appendChild(placeholder);

        if (!selectedModality) {
            offerSelect.disabled = true;
            offerSelect.value = '';
            return;
        }

        offerSelect.disabled = false;
        let restored = false;

        allOptions
            .filter((opt) => opt.modality === selectedModality)
            .forEach((opt) => {
                const optionEl = document.createElement('option');
                optionEl.value = opt.value;
                optionEl.textContent = opt.text;
                optionEl.setAttribute('data-modality', opt.modality);
                if (opt.value === currentOffer) {
                    optionEl.selected = true;
                    restored = true;
                }
                offerSelect.appendChild(optionEl);
            });

        if (!restored) {
            offerSelect.value = '';
        }
    }

    modalitySelect.addEventListener('change', filterOffers);
    filterOffers();
})();