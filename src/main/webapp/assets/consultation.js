(() => {
    const lines = document.querySelector("#prescription-lines");
    const template = document.querySelector("#prescription-line-template");
    const addButton = document.querySelector("#add-prescription-line");

    if (!lines || !template || !addButton) {
        return;
    }

    const updateLineLabels = () => {
        const rows = lines.querySelectorAll("[data-prescription-line]");
        rows.forEach((row, index) => {
            const number = index + 1;
            const inputs = row.querySelectorAll("input");
            row.querySelectorAll("[data-line-number]").forEach((label) => {
                label.textContent = number;
            });
            inputs[0].setAttribute("aria-label", `Médicament ${number}`);
            inputs[1].setAttribute("aria-label", `Posologie ${number}`);

            const removeButton = row.querySelector("[data-remove-prescription]");
            removeButton.setAttribute("aria-label", `Supprimer la ligne ${number}`);
            removeButton.hidden = rows.length === 1;
        });
    };

    addButton.addEventListener("click", () => {
        lines.append(template.content.cloneNode(true));
        updateLineLabels();
        lines.lastElementChild.querySelector("input").focus();
    });

    lines.addEventListener("click", (event) => {
        const removeButton = event.target.closest("[data-remove-prescription]");
        if (!removeButton) {
            return;
        }

        removeButton.closest("[data-prescription-line]").remove();
        updateLineLabels();
    });

    updateLineLabels();
})();
