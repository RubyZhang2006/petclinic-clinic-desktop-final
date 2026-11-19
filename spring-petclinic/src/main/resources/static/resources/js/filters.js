// Delegation also covers forms replaced by the reception dashboard refresh.
(() => {
  const submitted = new WeakSet();
  document.addEventListener('submit', event => {
    const form = event.target.closest('form[data-auto-filter]');
    if (form && form.method.toLowerCase() === 'get') submitted.add(form);
  });
  document.addEventListener('change', event => {
    const control = event.target;
    const form = control.closest('form[data-auto-filter]');
    if (!form || form.method.toLowerCase() !== 'get' || submitted.has(form)
        || !control.matches('select,input') || control.disabled || control.readOnly
        || control.type === 'hidden') return;
    const start = (form.elements.namedItem('date') || form.elements.namedItem('from'));
    const end = (form.elements.namedItem('endDate') || form.elements.namedItem('to'));
    if (start && end && start.value && end.value && start.value > end.value) {
      if (control === end) start.value = end.value;
      else end.value = start.value;
    }
    for (const name of ['page', 'previousPage']) {
      const field = form.elements.namedItem(name);
      if (field) field.value = '0';
    }
    form.requestSubmit();
  });
})();
