import os
import glob

replacements = {
    'android:background="#F5F5F5"': 'android:background="?android:attr/colorBackground"',
    'android:background="#FFFFFF"': 'android:background="?attr/colorSurface"',
    'android:background="#EEEEEE"': 'android:background="?attr/colorSurfaceVariant"',
    'android:background="#2196F3"': 'android:background="?attr/colorPrimary"',
    'android:textColor="#333333"': 'android:textColor="?android:attr/textColorPrimary"',
    'android:textColor="#212121"': 'android:textColor="?android:attr/textColorPrimary"',
    'android:textColor="#000000"': 'android:textColor="?android:attr/textColorPrimary"',
    'android:textColor="#333"': 'android:textColor="?android:attr/textColorPrimary"',
    'android:textColor="#666666"': 'android:textColor="?android:attr/textColorSecondary"',
    'android:textColor="#757575"': 'android:textColor="?android:attr/textColorSecondary"',
    'android:textColor="#666"': 'android:textColor="?android:attr/textColorSecondary"',
    'android:backgroundTint="#2196F3"': 'android:backgroundTint="?attr/colorPrimary"',
    'android:textColor="#2196F3"': 'android:textColor="?attr/colorPrimary"',
    'android:thumbTint="#2196F3"': 'android:thumbTint="?attr/colorPrimary"',
    'android:trackTint="#BBDEFB"': 'android:trackTint="?attr/colorPrimaryContainer"'
}

layout_dir = "app/src/main/res/layout"
files_changed = 0
for filepath in glob.glob(os.path.join(layout_dir, "*.xml")):
    with open(filepath, 'r') as f:
        content = f.read()
    
    new_content = content
    for old, new in replacements.items():
        new_content = new_content.replace(old, new)
        
    if content != new_content:
        with open(filepath, 'w') as f:
            f.write(new_content)
        files_changed += 1

print(f"Updated {files_changed} files.")
