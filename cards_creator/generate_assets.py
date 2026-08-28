import json
import csv
import qrcode
import os

# 1. Setup Input and Output paths
json_file = 'Hitstar_liellie_mor.json'
output_csv = 'Hitstar_Cards_Data.csv'
qr_folder = 'QR_Codes'

# Create the folder for the QR images if it doesn't exist
os.makedirs(qr_folder, exist_ok=True)

# 2. Load the JSON data
with open(json_file, 'r', encoding='utf-8') as f:
    songs_data = json.load(f)

# 3. Prepare the CSV file
csv_headers = ['song_id', 'title', 'artist', 'sender', 'rating', 'qr_image_path']

with open(output_csv, 'w', newline='', encoding='utf-8') as f:
    writer = csv.DictWriter(f, fieldnames=csv_headers)
    writer.writeheader()

    for song in songs_data:
        song_id = song['song_id']
        
        # 4. Generate the QR Code containing ONLY the internal song_id
        qr = qrcode.QRCode(
            version=1,
            error_correction=qrcode.constants.ERROR_CORRECT_H,
            box_size=10,
            border=2,
        )
        qr.add_data(song_id)
        qr.make(fit=True)

        # Create a clean, high-res image
        img = qr.make_image(fill_color="black", back_color="white")
        qr_filename = f"{song_id}.png"
        qr_filepath = os.path.join(qr_folder, qr_filename)
        img.save(qr_filepath)

        # 5. Write the row to the CSV for your sister
        writer.writerow({
            'song_id': song_id,
            'title': song['title'],
            'artist': song['artist'],
            'sender': song['sender'],
            'rating': song['rating'],
            'qr_image_path': f"@{qr_filepath}" # The @ symbol helps InDesign recognize it as an image
        })

print(f"Success! Generated {len(songs_data)} QR codes in the '{qr_folder}' folder and created '{output_csv}'.")