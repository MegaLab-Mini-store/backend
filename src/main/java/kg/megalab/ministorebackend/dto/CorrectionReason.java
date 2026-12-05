package kg.megalab.ministorebackend.dto;

public enum CorrectionReason {
    ENTRY_ERROR("Ошибка ввода"),
    RECOUNT("Пересчёт склада"),
    DAMAGED("Порча или брак"),
    SUPPLIER_ERROR("Ошибка поставщика"),
    OTHER("Другое");

    private final String label;

    CorrectionReason(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}