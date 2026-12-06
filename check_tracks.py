import os
import sys
from google.oauth2 import service_account
from googleapiclient.discovery import build

PACKAGE_NAME = 'com.gpsspy.gpstracker'

def main():
    key_file = sys.argv[1] if len(sys.argv) > 1 else os.environ.get('PLAY_CONSOLE_KEY_FILE', '')
    if not key_file or not os.path.exists(key_file):
        print("Set PLAY_CONSOLE_KEY_FILE or pass key path as the first argument.")
        return

    credentials = service_account.Credentials.from_service_account_file(
        key_file, scopes=['https://www.googleapis.com/auth/androidpublisher']
    )
    service = build('androidpublisher', 'v3', credentials=credentials)
    
    try:
        print("Creating edit...")
        edit_request = service.edits().insert(body={}, packageName=PACKAGE_NAME)
        edit = edit_request.execute()
        edit_id = edit['id']
        
        print("\nFetching tracks...")
        tracks_response = service.edits().tracks().list(
            packageName=PACKAGE_NAME, editId=edit_id
        ).execute()
        
        tracks = tracks_response.get('tracks', [])
        for track in tracks:
            print(f"Track: {track.get('track')}")
            for release in track.get('releases', []):
                print(f"  Release Name: {release.get('name')}")
                print(f"  Version Codes: {release.get('versionCodes')}")
                
        service.edits().delete(packageName=PACKAGE_NAME, editId=edit_id).execute()
    except Exception as e:
        print(f"Error occurred: {e}")

if __name__ == '__main__':
    main()
