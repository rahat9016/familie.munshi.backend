-- M9 (database audit 2026-12-29), decided 2026-12-29: supplier currency is an
-- ISO-4217 code ("USD"), not a display name ("US Dollar").
--
-- Backfill: blank -> NULL; a known English currency name (same list as the
-- admin UI, src/types/common/currency.ts) or a code in any case -> the upper
-- case code. Anything else stops the migration so no value is guessed.
--
-- Not changed (reviewed, see audit report):
--   * suppliers.branch is the supplier's own office label ("Dhaka, BD01"),
--     not a Familie Munshi branch, so it gets no FK to branches;
--   * materials.material_class stays text: a class_id FK needs an API change
--     (expand/contract), planned separately.

SET LOCAL lock_timeout = '5s';

CREATE TEMPORARY TABLE v44_currency (code char(3) PRIMARY KEY, name text NOT NULL) ON COMMIT DROP;
INSERT INTO v44_currency (code, name) VALUES
    ('AFN', 'Afghan Afghani'),
    ('ALL', 'Albanian Lek'),
    ('DZD', 'Algerian Dinar'),
    ('AOA', 'Angolan Kwanza'),
    ('ARS', 'Argentine Peso'),
    ('AMD', 'Armenian Dram'),
    ('AWG', 'Aruban Florin'),
    ('AUD', 'Australian Dollar'),
    ('AZN', 'Azerbaijani Manat'),
    ('BSD', 'Bahamian Dollar'),
    ('BHD', 'Bahraini Dinar'),
    ('BDT', 'Bangladeshi Taka'),
    ('BBD', 'Barbadian Dollar'),
    ('BYN', 'Belarusian Ruble'),
    ('BZD', 'Belize Dollar'),
    ('BMD', 'Bermudan Dollar'),
    ('BTN', 'Bhutanese Ngultrum'),
    ('BOB', 'Bolivian Boliviano'),
    ('BAM', 'Bosnia-Herzegovina Convertible Mark'),
    ('BWP', 'Botswanan Pula'),
    ('BRL', 'Brazilian Real'),
    ('GBP', 'British Pound'),
    ('BND', 'Brunei Dollar'),
    ('BGN', 'Bulgarian Lev'),
    ('BIF', 'Burundian Franc'),
    ('KHR', 'Cambodian Riel'),
    ('CAD', 'Canadian Dollar'),
    ('CVE', 'Cape Verdean Escudo'),
    ('XCG', 'Caribbean guilder'),
    ('KYD', 'Cayman Islands Dollar'),
    ('XAF', 'Central African CFA Franc'),
    ('XPF', 'CFP Franc'),
    ('CLP', 'Chilean Peso'),
    ('CNY', 'Chinese Yuan'),
    ('COP', 'Colombian Peso'),
    ('KMF', 'Comorian Franc'),
    ('CDF', 'Congolese Franc'),
    ('CRC', 'Costa Rican Colón'),
    ('HRK', 'Croatian Kuna'),
    ('CUC', 'Cuban Convertible Peso'),
    ('CUP', 'Cuban Peso'),
    ('CZK', 'Czech Koruna'),
    ('DKK', 'Danish Krone'),
    ('DJF', 'Djiboutian Franc'),
    ('DOP', 'Dominican Peso'),
    ('XCD', 'East Caribbean Dollar'),
    ('EGP', 'Egyptian Pound'),
    ('ERN', 'Eritrean Nakfa'),
    ('ETB', 'Ethiopian Birr'),
    ('EUR', 'Euro'),
    ('FKP', 'Falkland Islands Pound'),
    ('FJD', 'Fijian Dollar'),
    ('GMD', 'Gambian Dalasi'),
    ('GEL', 'Georgian Lari'),
    ('GHS', 'Ghanaian Cedi'),
    ('GIP', 'Gibraltar Pound'),
    ('GTQ', 'Guatemalan Quetzal'),
    ('GNF', 'Guinean Franc'),
    ('GYD', 'Guyanaese Dollar'),
    ('HTG', 'Haitian Gourde'),
    ('HNL', 'Honduran Lempira'),
    ('HKD', 'Hong Kong Dollar'),
    ('HUF', 'Hungarian Forint'),
    ('ISK', 'Icelandic Króna'),
    ('INR', 'Indian Rupee'),
    ('IDR', 'Indonesian Rupiah'),
    ('IRR', 'Iranian Rial'),
    ('IQD', 'Iraqi Dinar'),
    ('ILS', 'Israeli New Shekel'),
    ('JMD', 'Jamaican Dollar'),
    ('JPY', 'Japanese Yen'),
    ('JOD', 'Jordanian Dinar'),
    ('KZT', 'Kazakhstani Tenge'),
    ('KES', 'Kenyan Shilling'),
    ('KWD', 'Kuwaiti Dinar'),
    ('KGS', 'Kyrgystani Som'),
    ('LAK', 'Laotian Kip'),
    ('LBP', 'Lebanese Pound'),
    ('LSL', 'Lesotho Loti'),
    ('LRD', 'Liberian Dollar'),
    ('LYD', 'Libyan Dinar'),
    ('MOP', 'Macanese Pataca'),
    ('MKD', 'Macedonian Denar'),
    ('MGA', 'Malagasy Ariary'),
    ('MWK', 'Malawian Kwacha'),
    ('MYR', 'Malaysian Ringgit'),
    ('MVR', 'Maldivian Rufiyaa'),
    ('MRU', 'Mauritanian Ouguiya'),
    ('MUR', 'Mauritian Rupee'),
    ('MXN', 'Mexican Peso'),
    ('MDL', 'Moldovan Leu'),
    ('MNT', 'Mongolian Tugrik'),
    ('MAD', 'Moroccan Dirham'),
    ('MZN', 'Mozambican Metical'),
    ('MMK', 'Myanmar Kyat'),
    ('NAD', 'Namibian Dollar'),
    ('NPR', 'Nepalese Rupee'),
    ('ANG', 'Netherlands Antillean Guilder'),
    ('TWD', 'New Taiwan Dollar'),
    ('NZD', 'New Zealand Dollar'),
    ('NIO', 'Nicaraguan Córdoba'),
    ('NGN', 'Nigerian Naira'),
    ('KPW', 'North Korean Won'),
    ('NOK', 'Norwegian Krone'),
    ('OMR', 'Omani Rial'),
    ('PKR', 'Pakistani Rupee'),
    ('PAB', 'Panamanian Balboa'),
    ('PGK', 'Papua New Guinean Kina'),
    ('PYG', 'Paraguayan Guarani'),
    ('PEN', 'Peruvian Sol'),
    ('PHP', 'Philippine Peso'),
    ('PLN', 'Polish Zloty'),
    ('QAR', 'Qatari Riyal'),
    ('RON', 'Romanian Leu'),
    ('RUB', 'Russian Ruble'),
    ('RWF', 'Rwandan Franc'),
    ('SVC', 'Salvadoran Colón'),
    ('WST', 'Samoan Tala'),
    ('STN', 'São Tomé & Príncipe Dobra'),
    ('SAR', 'Saudi Riyal'),
    ('RSD', 'Serbian Dinar'),
    ('SCR', 'Seychellois Rupee'),
    ('SLE', 'Sierra Leonean Leone'),
    ('SLL', 'Sierra Leonean Leone (1964—2022)'),
    ('SGD', 'Singapore Dollar'),
    ('SBD', 'Solomon Islands Dollar'),
    ('SOS', 'Somali Shilling'),
    ('ZAR', 'South African Rand'),
    ('KRW', 'South Korean Won'),
    ('SSP', 'South Sudanese Pound'),
    ('XDR', 'Special Drawing Rights'),
    ('LKR', 'Sri Lankan Rupee'),
    ('SHP', 'St. Helena Pound'),
    ('XSU', 'Sucre'),
    ('SDG', 'Sudanese Pound'),
    ('SRD', 'Surinamese Dollar'),
    ('SZL', 'Swazi Lilangeni'),
    ('SEK', 'Swedish Krona'),
    ('CHF', 'Swiss Franc'),
    ('SYP', 'Syrian Pound'),
    ('TJS', 'Tajikistani Somoni'),
    ('TZS', 'Tanzanian Shilling'),
    ('THB', 'Thai Baht'),
    ('TOP', 'Tongan Paʻanga'),
    ('TTD', 'Trinidad & Tobago Dollar'),
    ('TND', 'Tunisian Dinar'),
    ('TRY', 'Turkish Lira'),
    ('TMT', 'Turkmenistani Manat'),
    ('UGX', 'Ugandan Shilling'),
    ('UAH', 'Ukrainian Hryvnia'),
    ('AED', 'United Arab Emirates Dirham'),
    ('UYU', 'Uruguayan Peso'),
    ('USD', 'US Dollar'),
    ('UZS', 'Uzbekistani Som'),
    ('VUV', 'Vanuatu Vatu'),
    ('VES', 'Venezuelan Bolívar'),
    ('VND', 'Vietnamese Dong'),
    ('XOF', 'West African CFA Franc'),
    ('YER', 'Yemeni Rial'),
    ('ZMW', 'Zambian Kwacha'),
    ('ZWL', 'Zimbabwean Dollar (2009–2024)'),
    ('ZWG', 'Zimbabwean Gold');

UPDATE suppliers SET currency = NULL WHERE currency IS NOT NULL AND btrim(currency) = '';

UPDATE suppliers s SET currency = c.code
FROM v44_currency c
WHERE s.currency IS NOT NULL
  AND (lower(btrim(s.currency)) = lower(c.name) OR upper(btrim(s.currency)) = c.code);

DO $$
DECLARE
    bad bigint;
BEGIN
    SELECT count(*) INTO bad FROM suppliers WHERE currency IS NOT NULL AND currency !~ '^[A-Z]{3}$';
    IF bad > 0 THEN
        RAISE EXCEPTION 'V44: % suppliers have a currency that is not a known name or ISO code. Inspect: SELECT DISTINCT currency FROM suppliers WHERE currency !~ ''^[A-Z]{3}$''', bad;
    END IF;
END $$;

ALTER TABLE suppliers ALTER COLUMN currency TYPE varchar(3);
ALTER TABLE suppliers
    ADD CONSTRAINT ck_suppliers_currency CHECK (currency IS NULL OR currency ~ '^[A-Z]{3}$');

-- Rollback (codes stay codes; names are not restored):
--   ALTER TABLE suppliers DROP CONSTRAINT ck_suppliers_currency;
--   ALTER TABLE suppliers ALTER COLUMN currency TYPE varchar(100);
