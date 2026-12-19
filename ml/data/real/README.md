# Real messages for testing

Put real SMS here in any `.txt` file, one message per line:

    scam | ta | the message text
    safe | hi-rom | the message text

Languages: `en`, `hi`, `ta`, `te`, and romanized `hi-rom`, `ta-rom`, `te-rom`.

Before saving a message, ask the person who received it, and remove names, account numbers, phone
numbers and OTPs. These messages are used only for testing, never for training, and the `.txt` files
are kept out of git.

`build_dataset.py` puts these messages in `mobismish_data.zip`, which you upload to Google Colab. Only add
messages whose owners are happy with that.
